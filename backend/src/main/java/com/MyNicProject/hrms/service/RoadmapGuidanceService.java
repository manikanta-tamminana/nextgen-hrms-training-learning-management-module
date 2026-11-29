package com.MyNicProject.hrms.service;

import com.MyNicProject.hrms.ai.AiGenerationService;
import com.MyNicProject.hrms.ai.AiTasks;
import com.MyNicProject.hrms.ai.remote.AiContracts.*;
import com.MyNicProject.hrms.ai.remote.Grounding;
import com.MyNicProject.hrms.entity.*;
import com.MyNicProject.hrms.repository.LearningRoadmapRepository;
import com.MyNicProject.hrms.repository.TrainingModuleRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.json.JsonMapper;

import java.util.*;
import java.util.stream.Collectors;

/** Adds model-written guidance to a saved roadmap. The courses and their order are already fixed. */
@Service
public class RoadmapGuidanceService {

    private static final int MAX_TEXT = 1200;

    private final LearningRoadmapRepository roadmaps;
    private final TrainingModuleRepository modules;
    private final AiGenerationService generation;
    private final AiTasks tasks;
    private final JsonMapper json;
    private final TransactionTemplate transaction;

    public RoadmapGuidanceService(LearningRoadmapRepository roadmaps, TrainingModuleRepository modules,
                                  AiGenerationService generation, AiTasks tasks, JsonMapper json,
                                  PlatformTransactionManager transactions) {
        this.roadmaps = roadmaps;
        this.modules = modules;
        this.generation = generation;
        this.tasks = tasks;
        this.json = json;
        this.transaction = new TransactionTemplate(transactions);
    }

    /** Call after the roadmap was saved. Does nothing unless it is waiting for text. */
    public void request(Long roadmapId, String requesterId) {
        tasks.submit(() -> write(roadmapId, requesterId),
                () -> fail(roadmapId, "Too many AI requests are waiting"));
    }

    private void write(Long roadmapId, String requesterId) {
        try {
            NarrateRequest request = transaction.execute(status -> roadmaps.findById(roadmapId)
                    .filter(r -> r.getAi().getStatus() == AiStatus.PENDING)
                    .map(this::payload)
                    .orElse(null));
            if (request == null) {
                return;
            }
            var answer = generation.generate(requesterId, AiFeature.ROADMAP_NARRATIVE, "/v1/roadmaps/narrate",
                    request, NarrateResponse.class, NarrateResponse::meta, r -> grounded(request, r));
            transaction.executeWithoutResult(status -> roadmaps.findById(roadmapId).ifPresent(roadmap -> {
                answer.describe(roadmap.getAi());
                answer.value().ifPresent(text -> {
                    roadmap.setAiOverview(text.overview());
                    Map<Long, String> byModule = text.steps().stream().collect(Collectors.toMap(
                            StepGuidance::moduleId, StepGuidance::guidance));
                    roadmap.getSteps().forEach(step -> step.setAiGuidance(byModule.get(step.getModuleId())));
                });
            }));
        } catch (RuntimeException e) {
            fail(roadmapId, "The guidance could not be written");
            throw e;
        }
    }

    private void fail(Long roadmapId, String note) {
        transaction.executeWithoutResult(status -> roadmaps.findById(roadmapId).ifPresent(roadmap -> {
            roadmap.getAi().setStatus(AiStatus.FAILED);
            roadmap.getAi().setNote(note);
        }));
    }

    private NarrateRequest payload(LearningRoadmap roadmap) {
        Map<Long, String> descriptions = modules.findAllById(
                        roadmap.getSteps().stream().map(RoadmapStep::getModuleId).toList()).stream()
                .collect(Collectors.toMap(TrainingModule::getId,
                        m -> m.getDescription() == null ? "" : m.getDescription()));
        return new NarrateRequest(roadmap.getJobRoleName(), roadmap.getStartScore(), roadmap.getProjectedScore(),
                roadmap.getTargets().stream().map(t -> new Target(t.getSkillName(), t.getCurrentLevel(),
                        t.getRequiredLevel(), t.getProjectedLevel())).toList(),
                roadmap.getSteps().stream().map(s -> new Step(s.getStepNo(), s.getModuleId(), s.getModuleName(),
                        descriptions.getOrDefault(s.getModuleId(), ""), Texts.split(s.getRequiresFirst()),
                        s.getSkills().stream().map(c -> new Closes(c.getSkillName(), c.getFromLevel(),
                                c.getToLevel(), c.getPoints())).toList(),
                        s.getScoreAfter())).toList(),
                roadmap.getTargets().stream().filter(t -> t.getProjectedLevel() < t.getRequiredLevel())
                        .map(RoadmapTarget::getSkillName).toList());
    }

    private Optional<NarrateResponse> grounded(NarrateRequest request, NarrateResponse response) {
        if (response.steps() == null) {
            return Optional.empty();
        }
        Grounding grounding = Grounding.in(json.writeValueAsString(request));
        Set<Long> planned = request.steps().stream().map(Step::moduleId).collect(Collectors.toSet());
        Set<Long> seen = new HashSet<>();
        List<StepGuidance> steps = response.steps().stream()
                .filter(Objects::nonNull)
                .filter(s -> planned.contains(s.moduleId()) && grounding.accepts(s.guidance(), MAX_TEXT)
                        && seen.add(s.moduleId()))
                .toList();
        if (steps.isEmpty()) {
            return Optional.empty();
        }
        String overview = grounding.accepts(response.overview(), MAX_TEXT) ? response.overview() : null;
        return Optional.of(new NarrateResponse(overview, steps, response.meta()));
    }
}
