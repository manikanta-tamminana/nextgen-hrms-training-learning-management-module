package com.MyNicProject.hrms.service;

import com.MyNicProject.hrms.ai.AiGenerationService;
import com.MyNicProject.hrms.ai.AiTasks;
import com.MyNicProject.hrms.ai.remote.AiContracts.*;
import com.MyNicProject.hrms.ai.remote.Grounding;
import com.MyNicProject.hrms.dto.PageResponse;
import com.MyNicProject.hrms.dto.WorkforceInsightResponse;
import com.MyNicProject.hrms.dto.WorkforceInsightSummary;
import com.MyNicProject.hrms.entity.*;
import com.MyNicProject.hrms.exception.ApiException;
import com.MyNicProject.hrms.learning.InsightRules;
import com.MyNicProject.hrms.repository.EmployeeRepository;
import com.MyNicProject.hrms.repository.WorkforceInsightRepository;
import com.MyNicProject.hrms.security.CurrentUser;
import com.MyNicProject.hrms.security.RateLimiter;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Management insights: facts calculated here, rule findings drawn from them at
 * once, and a model's interpretation added afterwards when one is available. The
 * model sees only the fact sentences and must cite them.
 */
@Service
public class WorkforceInsightService {

    private static final int MAX_FINDINGS = 8;

    private final WorkforceMetricsService metrics;
    private final WorkforceInsightRepository insights;
    private final EmployeeRepository employees;
    private final AiGenerationService generation;
    private final AiTasks tasks;
    private final AuditService audit;
    private final RateLimiter rateLimiter;
    private final Clock clock;
    private final TransactionTemplate transaction;

    public WorkforceInsightService(WorkforceMetricsService metrics, WorkforceInsightRepository insights,
                                   EmployeeRepository employees, AiGenerationService generation, AiTasks tasks,
                                   AuditService audit, RateLimiter rateLimiter, Clock clock,
                                   PlatformTransactionManager transactions) {
        this.metrics = metrics;
        this.insights = insights;
        this.employees = employees;
        this.generation = generation;
        this.tasks = tasks;
        this.audit = audit;
        this.rateLimiter = rateLimiter;
        this.clock = clock;
        this.transaction = new TransactionTemplate(transactions);
    }

    public WorkforceInsightResponse generate(CurrentUser user, boolean interpret) {
        requireOfficer(user);
        rateLimiter.check("generate:" + user.employeeId(), 10, Duration.ofMinutes(1),
                "Too many requests. Please wait a minute and try again");
        Long id = transaction.execute(status -> {
            InsightRules.Result result = InsightRules.from(metrics.metrics(user));
            WorkforceInsight insight = new WorkforceInsight();
            insight.setGeneratedBy(employees.getReferenceById(user.employeeId()));
            insight.setCreatedAt(LocalDateTime.now(clock));
            result.facts().forEach(f -> insight.getFacts()
                    .add(new InsightFact(f.id(), Texts.cut(f.statement(), 500))));
            result.findings().forEach(f -> insight.getFindings().add(finding(f, TextSource.RULES)));
            if (interpret) {
                generation.expectText(insight.getAi());
            }
            insights.save(insight);
            audit.record(user.employeeId(), AuditAction.INSIGHT_GENERATED, AuditedType.INSIGHT, insight.getId(),
                    null, insight.getFacts().size() + " fact(s)");
            return insight.getId();
        });
        request(id, user.employeeId());
        return get(user, id);
    }

    /** Asks the model for its interpretation again. */
    public WorkforceInsightResponse interpret(CurrentUser user, Long id) {
        requireOfficer(user);
        rateLimiter.check("generate:" + user.employeeId(), 10, Duration.ofMinutes(1),
                "Too many requests. Please wait a minute and try again");
        transaction.executeWithoutResult(status -> {
            WorkforceInsight insight = require(id);
            if (insight.getAi().getStatus() == AiStatus.PENDING) {
                throw ApiException.conflict("An interpretation is already being written");
            }
            generation.expectText(insight.getAi());
        });
        request(id, user.employeeId());
        return get(user, id);
    }

    public WorkforceInsightResponse get(CurrentUser user, Long id) {
        requireOfficer(user);
        return transaction.execute(status -> WorkforceInsightResponse.from(require(id)));
    }

    public PageResponse<WorkforceInsightSummary> history(CurrentUser user, int page, int size) {
        requireOfficer(user);
        var request = PageRequest.of(Math.max(page, 0), Math.clamp(size, 1, 100),
                Sort.by(Sort.Direction.DESC, "id"));
        return transaction.execute(status -> PageResponse.of(insights.findAll(request),
                i -> new WorkforceInsightSummary(i.getId(), i.getCreatedAt(), i.getGeneratedBy().getName(),
                        i.getAi().getStatus())));
    }

    // ---------------------------------------------------------- model interpretation

    private void request(Long id, String requesterId) {
        tasks.submit(() -> write(id, requesterId), () -> fail(id, "Too many AI requests are waiting"));
    }

    private void write(Long id, String requesterId) {
        try {
            InterpretRequest request = transaction.execute(status -> insights.findById(id)
                    .filter(i -> i.getAi().getStatus() == AiStatus.PENDING)
                    .map(i -> new InterpretRequest(i.getFacts().stream()
                            .map(f -> new Fact(f.getFactId(), f.getStatement())).toList()))
                    .orElse(null));
            if (request == null) {
                return;
            }
            var answer = generation.generate(requesterId, AiFeature.WORKFORCE_INSIGHT, "/v1/insights/interpret",
                    request, InterpretResponse.class, InterpretResponse::meta, r -> grounded(request, r));
            transaction.executeWithoutResult(status -> insights.findById(id).ifPresent(insight -> {
                answer.describe(insight.getAi());
                answer.value().ifPresent(result -> {
                    insight.getFindings().removeIf(f -> f.getSource() != TextSource.RULES);
                    result.findings().forEach(f -> insight.getFindings().add(finding(f, answer.source())));
                });
            }));
        } catch (RuntimeException e) {
            fail(id, "The interpretation could not be written");
            throw e;
        }
    }

    private void fail(Long id, String note) {
        transaction.executeWithoutResult(status -> insights.findById(id).ifPresent(insight -> {
            insight.getAi().setStatus(AiStatus.FAILED);
            insight.getAi().setNote(note);
        }));
    }

    /** Keeps findings that cite supplied facts and use no figure outside the facts they cite. */
    private static Optional<InterpretResponse> grounded(InterpretRequest request, InterpretResponse response) {
        if (response.findings() == null) {
            return Optional.empty();
        }
        Map<String, String> facts = request.facts().stream()
                .collect(Collectors.toMap(Fact::id, Fact::statement));
        List<Finding> kept = response.findings().stream()
                .filter(Objects::nonNull)
                .filter(f -> f.factIds() != null && !f.factIds().isEmpty()
                        && facts.keySet().containsAll(f.factIds()))
                .filter(f -> {
                    Grounding cited = Grounding.in(f.factIds().stream().map(facts::get)
                            .collect(Collectors.joining(" ")));
                    return cited.accepts(f.title(), 200) && cited.accepts(f.interpretation(), 1500)
                            && cited.accepts(f.suggestedAction(), 1000);
                })
                .limit(MAX_FINDINGS)
                .toList();
        return kept.isEmpty() ? Optional.empty() : Optional.of(new InterpretResponse(kept, response.meta()));
    }

    private static InsightFinding finding(Finding f, TextSource source) {
        return new InsightFinding(Texts.cut(f.title(), 200), Texts.cut(f.interpretation(), 1500),
                Texts.cut(f.suggestedAction(), 1000),
                Texts.cut(f.factIds().stream().distinct().collect(Collectors.joining(",")), 500), source);
    }

    private WorkforceInsight require(Long id) {
        return insights.findById(id).orElseThrow(() -> ApiException.notFound("Insight not found"));
    }

    private static void requireOfficer(CurrentUser user) {
        if (!user.isAdmin()) {
            throw ApiException.forbidden("Only a reporting officer can see organisation figures");
        }
    }
}
