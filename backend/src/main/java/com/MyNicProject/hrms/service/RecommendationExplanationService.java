package com.MyNicProject.hrms.service;

import com.MyNicProject.hrms.ai.AiGenerationService;
import com.MyNicProject.hrms.ai.AiTasks;
import com.MyNicProject.hrms.ai.remote.AiContracts.*;
import com.MyNicProject.hrms.ai.remote.Grounding;
import com.MyNicProject.hrms.entity.*;
import com.MyNicProject.hrms.repository.RecommendationRunRepository;
import com.MyNicProject.hrms.repository.TrainingModuleRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.json.JsonMapper;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Adds model-written explanations to a saved run. The model chooses nothing: it
 * receives the courses already ranked and may only describe them. No database
 * transaction is open while it writes.
 */
@Service
public class RecommendationExplanationService {

    private static final int MAX_TEXT = 1200;

    private final RecommendationRunRepository runs;
    private final TrainingModuleRepository modules;
    private final AiGenerationService generation;
    private final AiTasks tasks;
    private final JsonMapper json;
    private final TransactionTemplate transaction;

    public RecommendationExplanationService(RecommendationRunRepository runs, TrainingModuleRepository modules,
                                            AiGenerationService generation, AiTasks tasks, JsonMapper json,
                                            PlatformTransactionManager transactions) {
        this.runs = runs;
        this.modules = modules;
        this.generation = generation;
        this.tasks = tasks;
        this.json = json;
        this.transaction = new TransactionTemplate(transactions);
    }

    /** Call after the run was saved. Does nothing unless the run is waiting for text. */
    public void request(Long runId, String requesterId) {
        tasks.submit(() -> write(runId, requesterId), () -> fail(runId, "Too many AI requests are waiting"));
    }

    private void write(Long runId, String requesterId) {
        try {
            ExplainRequest request = transaction.execute(status -> runs.findById(runId)
                    .filter(run -> run.getAi().getStatus() == AiStatus.PENDING)
                    .map(this::payload)
                    .orElse(null));
            if (request == null) {
                return;
            }
            var answer = generation.generate(requesterId, AiFeature.RECOMMENDATION_EXPLANATION,
                    "/v1/recommendations/explain", request, ExplainResponse.class, ExplainResponse::meta,
                    response -> grounded(request, response));
            transaction.executeWithoutResult(status -> runs.findById(runId).ifPresent(run -> {
                answer.describe(run.getAi());
                answer.value().ifPresent(text -> {
                    run.setAiSummary(text.summary());
                    Map<Long, String> byModule = text.items().stream().collect(Collectors.toMap(
                            CourseExplanation::moduleId, CourseExplanation::explanation));
                    run.getRecommendations().forEach(item ->
                            item.setAiExplanation(byModule.get(item.getModuleId())));
                });
            }));
        } catch (RuntimeException e) {
            fail(runId, "The explanation could not be written");
            throw e;
        }
    }

    private void fail(Long runId, String note) {
        transaction.executeWithoutResult(status -> runs.findById(runId).ifPresent(run -> {
            run.getAi().setStatus(AiStatus.FAILED);
            run.getAi().setNote(note);
        }));
    }

    /** Job role, skills, levels and course text only: nothing that identifies the person. */
    private ExplainRequest payload(RecommendationRun run) {
        Map<Long, String> descriptions = modules.findAllById(
                        run.getRecommendations().stream().map(Recommendation::getModuleId).toList()).stream()
                .collect(Collectors.toMap(TrainingModule::getId,
                        m -> m.getDescription() == null ? "" : m.getDescription()));
        List<Gap> gaps = run.getGaps().stream()
                .map(g -> new Gap(g.getSkillName(), g.getRequiredLevel(), g.getCurrentLevel(),
                        importance(g.getImportance()),
                        g.getEvidence() == SkillEvidence.VERIFIED || g.getEvidence() == SkillEvidence.TRAINING))
                .toList();
        List<Course> courses = run.getRecommendations().stream()
                .map(item -> new Course(item.getModuleId(), item.getModuleName(),
                        descriptions.getOrDefault(item.getModuleId(), ""), Texts.split(item.getRequiresFirst()),
                        item.getReadiness().name(), item.getScore(),
                        item.getSkills().stream().map(s -> new Closes(s.getSkillName(), s.getFromLevel(),
                                s.getToLevel(), s.getPoints())).toList()))
                .toList();
        return new ExplainRequest(run.getJobRoleName(), run.getGapScore(), gaps, courses);
    }

    /** Keeps explanations only for courses that were sent, with no invented figures. */
    private Optional<ExplainResponse> grounded(ExplainRequest request, ExplainResponse response) {
        if (response.items() == null) {
            return Optional.empty();
        }
        Grounding grounding = Grounding.in(json.writeValueAsString(request));
        Set<Long> offered = request.courses().stream().map(Course::moduleId).collect(Collectors.toSet());
        Set<Long> seen = new HashSet<>();
        List<CourseExplanation> items = response.items().stream()
                .filter(Objects::nonNull)
                .filter(item -> offered.contains(item.moduleId())
                        && grounding.accepts(item.explanation(), MAX_TEXT) && seen.add(item.moduleId()))
                .toList();
        if (items.isEmpty()) {
            return Optional.empty();
        }
        String summary = grounding.accepts(response.summary(), MAX_TEXT) ? response.summary() : null;
        return Optional.of(new ExplainResponse(summary, items, response.meta()));
    }

    private static String importance(int importance) {
        return importance == 3 ? "essential" : importance == 2 ? "important" : "useful";
    }
}
