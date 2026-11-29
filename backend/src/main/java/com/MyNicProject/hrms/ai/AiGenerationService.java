package com.MyNicProject.hrms.ai;

import com.MyNicProject.hrms.ai.remote.AiContracts;
import com.MyNicProject.hrms.ai.remote.AiServiceClient;
import com.MyNicProject.hrms.config.AppProperties;
import com.MyNicProject.hrms.entity.*;
import com.MyNicProject.hrms.service.AiUsageService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Optional;
import java.util.function.Function;

/**
 * Asks the AI service for written text, with everything that must surround such a
 * request: availability, limits, grounding checks, usage records and a clear
 * result when there is no text. Callers always keep their rule-written text.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AiGenerationService {

    private final AiServiceClient client;
    private final AiUsageService usage;
    private final AppProperties properties;

    /**
     * @param value the checked answer, empty when there is none
     * @param note  why there is none, in words that can be shown
     */
    public record Generated<T>(Optional<T> value, AiStatus status, TextSource source, String model,
                               String promptVersion, String note) {

        public void describe(AiNarrative narrative) {
            narrative.setStatus(status);
            narrative.setSource(source);
            narrative.setModel(model);
            narrative.setPromptVersion(promptVersion);
            narrative.setNote(note);
        }
    }

    /** Why it is not worth asking at all, in words that can be shown, or null if it is. */
    public String unavailableReason() {
        if (!client.configured()) {
            return "No AI service is configured";
        }
        return client.health().filter(AiContracts.Health::ready).isPresent()
                ? null : "The AI service is not ready";
    }

    /** Sets a saved result to wait for text, or says why none will come. */
    public void expectText(AiNarrative narrative) {
        String reason = unavailableReason();
        narrative.setStatus(reason == null ? AiStatus.PENDING : AiStatus.UNAVAILABLE);
        narrative.setSource(TextSource.RULES);
        narrative.setNote(reason);
    }

    /**
     * @param check returns the usable part of an answer, or empty if none of it passes
     */
    public <T> Generated<T> generate(String employeeId, AiFeature feature, String path, Object request,
                                     Class<T> type, Function<T, AiContracts.Meta> meta,
                                     Function<T, Optional<T>> check) {
        if (!client.configured()) {
            return none(AiStatus.UNAVAILABLE, unavailableReason());
        }
        String refusal = usage.generationRefusal(employeeId);
        if (refusal != null) {
            return none(AiStatus.UNAVAILABLE, refusal);
        }
        long started = System.nanoTime();
        Duration timeout = properties.ai().serviceTimeout();
        try {
            T answer = client.post(path, request, type, timeout);
            AiContracts.Meta reported = meta.apply(answer);
            Optional<T> accepted = check.apply(answer);
            usage.record(employeeId, feature, "service", reported, millisSince(started),
                    accepted.isPresent() ? AiOutcome.SUCCESS : AiOutcome.REJECTED);
            if (accepted.isEmpty() || reported == null) {
                log.warn("AI answer for {} rejected by the grounding checks", feature);
                return none(AiStatus.FAILED, "The AI answer did not match the data, so it was not used");
            }
            TextSource source = "mock".equals(reported.provider()) ? TextSource.MOCK : TextSource.AI;
            return new Generated<>(accepted, AiStatus.READY, source, reported.model(), reported.promptVersion(),
                    null);
        } catch (AiUnavailableException e) {
            usage.record(employeeId, feature, "service", e.usage(), millisSince(started), AiOutcome.FAILED);
            log.warn("AI request for {} failed: {}", feature, e.getMessage());
            return none(AiStatus.FAILED, e.getMessage());
        }
    }

    private static <T> Generated<T> none(AiStatus status, String note) {
        return new Generated<>(Optional.empty(), status, TextSource.RULES, null, null, note);
    }

    private static long millisSince(long started) {
        return (System.nanoTime() - started) / 1_000_000;
    }
}
