package com.MyNicProject.hrms.service;

import com.MyNicProject.hrms.ai.AiGenerationService;
import com.MyNicProject.hrms.dto.*;
import com.MyNicProject.hrms.entity.*;
import com.MyNicProject.hrms.exception.ApiException;
import com.MyNicProject.hrms.learning.LearningContext;
import com.MyNicProject.hrms.learning.RecommendationRanker;
import com.MyNicProject.hrms.repository.*;
import com.MyNicProject.hrms.security.CurrentUser;
import com.MyNicProject.hrms.security.RateLimiter;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

/**
 * Generates, keeps and reviews recommendations. Employees see their own, without
 * rejected ones; reporting officers see all and decide, but never about themselves.
 */
@Service
@RequiredArgsConstructor
@Transactional
public class RecommendationService {

    private static final int MAX_PAGE_SIZE = 100;
    private static final int GENERATIONS_PER_MINUTE = 10;

    private final LearningContextService learning;
    private final SkillGapService gaps;
    private final TrainingAssignmentService assignments;
    private final RecommendationRunRepository runs;
    private final RecommendationRepository recommendations;
    private final EmployeeRepository employees;
    private final EnrollmentRepository enrollments;
    private final AiGenerationService generation;
    private final AuditService audit;
    private final RateLimiter rateLimiter;
    private final Clock clock;

    /**
     * Saves a new current run and keeps the earlier ones. When {@code explain} is set and
     * a model is available the run is saved as PENDING; the caller then requests the text.
     */
    public Long generate(CurrentUser user, String employeeId, boolean explain) {
        rateLimiter.check("generate:" + user.employeeId(), GENERATIONS_PER_MINUTE, Duration.ofMinutes(1),
                "Too many requests. Please wait a minute and try again");
        LearningContext context = learning.forEmployee(user, employeeId);
        Employee employee = requireStaff(employeeId);
        RecommendationRanker.Result result = RecommendationRanker.rank(context);
        LocalDateTime now = LocalDateTime.now(clock);
        runs.supersede(employeeId, now);

        var summary = context.assessment().summary();
        RecommendationRun run = new RecommendationRun();
        run.setEmployee(employees.getReferenceById(employeeId));
        run.setGeneratedBy(employees.getReferenceById(user.employeeId()));
        run.setCreatedAt(now);
        run.setFormulaVersion(RecommendationRanker.FORMULA_VERSION);
        run.setJobRoleName(employee.getJobRole() == null ? null : employee.getJobRole().getName());
        run.setGapScore(summary.score());
        run.setCoverage(summary.coverage());
        run.setGapPoints(summary.gapPoints());
        run.setMaximumPoints(summary.maximumPoints());
        run.setSummary(Texts.cut(result.summary(), 2000));
        result.gaps().forEach(open -> run.getGaps().add(new RunGap(open.gap().skillId(), open.gap().skill(),
                open.gap().requiredLevel(), open.gap().currentLevel(), open.gap().importance(),
                open.gap().evidence(), open.bestCourseLevel())));
        int rank = 0;
        for (RecommendationRanker.Ranked ranked : result.recommendations()) {
            Recommendation item = new Recommendation();
            item.setRun(run);
            item.setModuleId(ranked.course().id());
            item.setModuleName(ranked.course().name());
            item.setRankNo(++rank);
            item.setScore(ranked.score());
            item.setPointsClosed(ranked.pointsClosed());
            item.setReadiness(ranked.readiness());
            item.setAssigned(ranked.assigned());
            item.setRequiresFirst(Texts.lines(ranked.requiresFirst(), 3000));
            item.setRuleExplanation(Texts.cut(ranked.explanation(), 2000));
            ranked.closes().forEach(c -> item.getSkills().add(new ClosedSkill(c.skillId(), c.skill(),
                    c.fromLevel(), c.toLevel(), c.importance(), c.points())));
            run.getRecommendations().add(item);
        }
        if (explain && !run.getRecommendations().isEmpty()) {
            generation.expectText(run.getAi());
        }
        runs.saveAndFlush(run);
        audit.record(user.employeeId(), AuditAction.RECOMMENDATIONS_GENERATED, AuditedType.RECOMMENDATION_RUN,
                run.getId(), employeeId, run.getRecommendations().size() + " course(s); formula "
                        + run.getFormulaVersion());
        return run.getId();
    }

    /** Marks a current run as waiting for new model text. */
    public void expectExplanations(CurrentUser user, Long runId) {
        RecommendationRun run = visible(user, runId);
        if (run.getSupersededAt() != null) {
            throw ApiException.conflict("A newer set of recommendations exists");
        }
        if (run.getRecommendations().isEmpty()) {
            throw ApiException.conflict("There is nothing to explain");
        }
        if (run.getAi().getStatus() == AiStatus.PENDING) {
            throw ApiException.conflict("An explanation is already being written");
        }
        rateLimiter.check("generate:" + user.employeeId(), GENERATIONS_PER_MINUTE, Duration.ofMinutes(1),
                "Too many requests. Please wait a minute and try again");
        generation.expectText(run.getAi());
    }

    @Transactional(readOnly = true)
    public RecommendationRunResponse get(CurrentUser user, Long runId) {
        return response(user, visible(user, runId));
    }

    @Transactional(readOnly = true)
    public RecommendationRunResponse latest(CurrentUser user, String employeeId) {
        requireAccess(user, employeeId);
        return runs.findCurrent(employeeId)
                .map(run -> response(user, run))
                .orElseThrow(() -> ApiException.notFound("No recommendations have been generated yet"));
    }

    @Transactional(readOnly = true)
    public PageResponse<RecommendationRunSummary> history(CurrentUser user, String employeeId, int page, int size) {
        requireAccess(user, employeeId);
        var request = PageRequest.of(Math.max(page, 0), Math.clamp(size, 1, MAX_PAGE_SIZE),
                Sort.by(Sort.Direction.DESC, "id"));
        return PageResponse.of(runs.findByEmployeeEmployeeId(employeeId, request), run -> {
            List<Recommendation> shown = shownTo(user, run);
            return new RecommendationRunSummary(run.getId(), run.getCreatedAt(), run.getGeneratedBy().getName(),
                    run.getSupersededAt() == null, run.getGapScore(), shown.size(),
                    count(shown, ReviewStatus.APPROVED), count(shown, ReviewStatus.REJECTED),
                    run.getAi().getStatus());
        });
    }

    @Transactional(readOnly = true)
    public PageResponse<PendingRecommendationResponse> byStatus(ReviewStatus status, int page, int size) {
        var request = PageRequest.of(Math.max(page, 0), Math.clamp(size, 1, MAX_PAGE_SIZE));
        return PageResponse.of(recommendations.findCurrentByStatus(status, request), item -> {
            RecommendationRun run = item.getRun();
            Employee employee = run.getEmployee();
            return new PendingRecommendationResponse(item.getId(), run.getId(), employee.getEmployeeId(),
                    employee.getName(),
                    employee.getDepartment() == null ? null : employee.getDepartment().getName(),
                    item.getModuleId(), item.getModuleName(), item.getRankNo(), item.getScore(), item.getReadiness(),
                    item.getStatus(), item.getRuleExplanation(), run.getCreatedAt(), item.getVersion());
        });
    }

    public RecommendationRunResponse review(CurrentUser officer, Long recommendationId,
                                            ReviewDecisionRequest request) {
        if (!officer.isAdmin()) {
            throw ApiException.forbidden("Only a reporting officer can review recommendations");
        }
        String note = Texts.trimToNull(request.note());
        if (request.decision() == ReviewStatus.PROPOSED) {
            throw ApiException.badRequest("Choose Approved or Rejected");
        }
        if (request.decision() == ReviewStatus.REJECTED && note == null) {
            throw ApiException.badRequest("Explain why the recommendation is rejected");
        }
        boolean assign = Boolean.TRUE.equals(request.assign());
        if (assign && request.decision() != ReviewStatus.APPROVED) {
            throw ApiException.badRequest("Only an approved recommendation can be assigned");
        }
        Recommendation item = recommendations.findById(recommendationId)
                .orElseThrow(() -> ApiException.notFound("Recommendation not found"));
        RecommendationRun run = item.getRun();
        String employeeId = run.getEmployee().getEmployeeId();
        if (officer.employeeId().equals(employeeId)) {
            throw ApiException.forbidden("You cannot review your own recommendations");
        }
        if (run.getSupersededAt() != null) {
            throw ApiException.conflict("A newer set of recommendations exists. Review that one");
        }
        if (item.getVersion() != request.version()) {
            throw ApiException.conflict("This recommendation changed after you opened it. Check it again");
        }
        item.setStatus(request.decision());
        item.setReviewNote(note);
        item.setReviewedBy(employees.getReferenceById(officer.employeeId()));
        item.setReviewedAt(LocalDateTime.now(clock));
        recommendations.flush();
        if (assign && !enrollments.existsByEmployeeEmployeeIdAndModuleId(employeeId, item.getModuleId())) {
            assignments.enroll(officer, new EnrollmentRequest(employeeId, item.getModuleId(), request.dueDate()));
        }
        audit.record(officer.employeeId(), AuditAction.RECOMMENDATION_REVIEWED, AuditedType.RECOMMENDATION,
                item.getId(), employeeId, "module=" + item.getModuleName() + "; decision=" + request.decision()
                        + (note == null ? "" : "; note=" + note) + (assign ? "; assigned" : ""));
        return response(officer, runs.findById(run.getId()).orElseThrow());
    }

    // ---------------------------------------------------------- helpers

    private Employee requireStaff(String employeeId) {
        Employee employee = employees.findWithDepartment(employeeId)
                .orElseThrow(() -> ApiException.notFound("Employee not found"));
        if (!TrainingAssignmentService.COUNTED.contains(employee.getAccountStatus())) {
            throw ApiException.conflict("This account is not active, so training cannot be planned");
        }
        return employee;
    }

    private void requireAccess(CurrentUser user, String employeeId) {
        if (!user.isAdmin() && !user.employeeId().equals(employeeId)
                || !employees.existsById(employeeId)) {
            throw ApiException.notFound("Employee not found");
        }
    }

    /** Someone else's run is reported as missing to employees. */
    private RecommendationRun visible(CurrentUser user, Long runId) {
        return runs.findById(runId)
                .filter(run -> user.isAdmin() || run.getEmployee().getEmployeeId().equals(user.employeeId()))
                .orElseThrow(() -> ApiException.notFound("Recommendations not found"));
    }

    private static List<Recommendation> shownTo(CurrentUser user, RecommendationRun run) {
        return run.getRecommendations().stream()
                .filter(item -> user.isAdmin() || item.getStatus() != ReviewStatus.REJECTED)
                .toList();
    }

    private static int count(List<Recommendation> items, ReviewStatus status) {
        return (int) items.stream().filter(item -> item.getStatus() == status).count();
    }

    private RecommendationRunResponse response(CurrentUser user, RecommendationRun run) {
        Employee employee = run.getEmployee();
        boolean current = run.getSupersededAt() == null;
        List<Recommendation> shown = shownTo(user, run);
        // An overview may mention a rejected course, so it is withheld along with it.
        boolean hidden = shown.size() < run.getRecommendations().size();
        return new RecommendationRunResponse(run.getId(), employee.getEmployeeId(), employee.getName(),
                run.getJobRoleName(), run.getCreatedAt(), run.getGeneratedBy().getEmployeeId(),
                run.getGeneratedBy().getName(), current, current && outdated(user, run),
                run.getFormulaVersion(), run.getGapScore(), run.getCoverage(), run.getGapPoints(),
                run.getMaximumPoints(), run.getSummary(),
                NarrativeResponse.of(run.getAi(), hidden ? null : run.getAiSummary()),
                run.getGaps().stream().map(g -> new RecommendationRunResponse.Gap(g.getSkillId(), g.getSkillName(),
                        g.getRequiredLevel(), g.getCurrentLevel(), g.getImportance(), g.getEvidence(),
                        g.getBestCourseLevel())).toList(),
                shown.stream().map(item -> new RecommendationRunResponse.Item(item.getId(), item.getRankNo(),
                        item.getModuleId(), item.getModuleName(), item.getScore(), item.getPointsClosed(),
                        item.getReadiness(), item.isAssigned(), Texts.split(item.getRequiresFirst()),
                        item.getRuleExplanation(), item.getAiExplanation(), item.getStatus(),
                        item.getReviewedBy() == null ? null : item.getReviewedBy().getName(), item.getReviewedAt(),
                        item.getReviewNote(), item.getVersion(),
                        item.getSkills().stream().map(s -> new RecommendationRunResponse.Closes(s.getSkillId(),
                                s.getSkillName(), s.getFromLevel(), s.getToLevel(), s.getImportance(),
                                s.getPoints())).toList())).toList());
    }

    /** Whether the gaps differ from the ones this run was based on. */
    private boolean outdated(CurrentUser user, RecommendationRun run) {
        var now = gaps.forEmployee(user, run.getEmployee().getEmployeeId());
        if (now.summary().gapPoints() != run.getGapPoints()
                || now.summary().maximumPoints() != run.getMaximumPoints()) {
            return true;
        }
        var open = now.skills().stream().filter(g -> g.gap() > 0)
                .map(g -> Objects.hash(g.skillId(), g.requiredLevel(), g.currentLevel(), g.importance()))
                .sorted().toList();
        var saved = run.getGaps().stream()
                .map(g -> Objects.hash(g.getSkillId(), g.getRequiredLevel(), g.getCurrentLevel(), g.getImportance()))
                .sorted().toList();
        return !open.equals(saved);
    }
}
