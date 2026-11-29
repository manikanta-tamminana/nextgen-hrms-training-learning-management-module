package com.MyNicProject.hrms.service;

import com.MyNicProject.hrms.ai.remote.AiContracts.Meta;
import com.MyNicProject.hrms.config.AppProperties;
import com.MyNicProject.hrms.dto.AiUsageResponse;
import com.MyNicProject.hrms.entity.AiCall;
import com.MyNicProject.hrms.entity.AiFeature;
import com.MyNicProject.hrms.entity.AiOutcome;
import com.MyNicProject.hrms.exception.ApiException;
import com.MyNicProject.hrms.repository.AiCallRepository;
import com.MyNicProject.hrms.repository.AiUsageRow;
import com.MyNicProject.hrms.repository.EmployeeRepository;
import lombok.RequiredArgsConstructor;
import org.slf4j.MDC;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Records AI requests and enforces the limits that depend on them. Because the
 * record is in the database, limits survive a restart.
 */
@Service
@RequiredArgsConstructor
@Transactional
public class AiUsageService {

    private static final BigDecimal MILLION = BigDecimal.valueOf(1_000_000);
    private static final Set<AiFeature> GENERATIONS = EnumSet.complementOf(EnumSet.of(AiFeature.ASSISTANT));

    private final AiCallRepository calls;
    private final EmployeeRepository employees;
    private final AppProperties properties;
    private final Clock clock;

    /** @param meta what answered; null when the request failed before anything was reported */
    public void record(String employeeId, AiFeature feature, String provider, Meta meta, long durationMs,
                       AiOutcome outcome) {
        long input = meta == null ? 0 : meta.inputTokens();
        long output = meta == null ? 0 : meta.outputTokens();
        calls.save(AiCall.builder()
                .createdAt(LocalDateTime.now(clock))
                .requestId(MDC.get("requestId"))
                .employee(employees.getReferenceById(employeeId))
                .feature(feature)
                .provider(meta == null || meta.provider() == null ? provider : meta.provider())
                .model(meta == null ? null : meta.model())
                .promptVersion(meta == null ? null : meta.promptVersion())
                .inputTokens(input)
                .outputTokens(output)
                .estimatedCostUsd(cost(input, output))
                .durationMs(durationMs)
                .outcome(outcome)
                .build());
    }

    /** @throws ApiException 429 when this person has used today's assistant messages */
    @Transactional(readOnly = true)
    public void requireAssistantAllowance(String employeeId) {
        if (calls.countForEmployee(employeeId, Set.of(AiFeature.ASSISTANT), yesterday())
                >= properties.ai().messagesPerDay()) {
            throw ApiException.tooManyRequests(
                    "You have reached today's assistant limit. Please try again tomorrow");
        }
    }

    /** Why a model must not be asked for generated text right now, or null if it may. */
    @Transactional(readOnly = true)
    public String generationRefusal(String employeeId) {
        if (calls.countForEmployee(employeeId, GENERATIONS, yesterday()) >= properties.ai().generationsPerDay()) {
            return "Today's limit for AI-written text is reached";
        }
        return budgetSpent() ? "The daily AI usage budget is used up" : null;
    }

    @Transactional(readOnly = true)
    public boolean budgetSpent() {
        long budget = properties.ai().dailyTokenBudget();
        return budget > 0 && calls.tokensSince(yesterday()) >= budget;
    }

    @Transactional(readOnly = true)
    public AiUsageResponse summary(int days) {
        int period = Math.clamp(days, 1, 366);
        List<AiUsageRow> rows = calls.summarise(LocalDateTime.now(clock).minusDays(period));
        long total = rows.stream().mapToLong(AiUsageRow::calls).sum();
        long priced = rows.stream().mapToLong(AiUsageRow::pricedCalls).sum();
        BigDecimal cost = priced == 0 ? null : rows.stream().map(AiUsageRow::estimatedCostUsd)
                .filter(Objects::nonNull).reduce(BigDecimal.ZERO, BigDecimal::add);
        long budget = properties.ai().dailyTokenBudget();
        return new AiUsageResponse(period, total,
                rows.stream().mapToLong(AiUsageRow::inputTokens).sum(),
                rows.stream().mapToLong(AiUsageRow::outputTokens).sum(),
                cost, total - priced, calls.tokensSince(yesterday()), budget > 0 ? budget : null, rows);
    }

    /** Null unless prices are configured and tokens were used. */
    private BigDecimal cost(long input, long output) {
        BigDecimal in = properties.ai().inputPricePerMillion();
        BigDecimal out = properties.ai().outputPricePerMillion();
        if (in.signum() <= 0 || out.signum() <= 0 || input + output == 0) {
            return null;
        }
        return in.multiply(BigDecimal.valueOf(input)).add(out.multiply(BigDecimal.valueOf(output)))
                .divide(MILLION, 6, RoundingMode.HALF_UP);
    }

    private LocalDateTime yesterday() {
        return LocalDateTime.now(clock).minusDays(1);
    }
}
