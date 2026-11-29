package com.MyNicProject.hrms.service;

import com.MyNicProject.hrms.ai.AiGenerationService;
import com.MyNicProject.hrms.dto.*;
import com.MyNicProject.hrms.entity.*;
import com.MyNicProject.hrms.exception.ApiException;
import com.MyNicProject.hrms.learning.CourseState;
import com.MyNicProject.hrms.learning.LearningContext;
import com.MyNicProject.hrms.learning.RoadmapPlanner;
import com.MyNicProject.hrms.repository.EmployeeRepository;
import com.MyNicProject.hrms.repository.LearningRoadmapRepository;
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
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Learning roadmaps. The order of courses comes from {@link RoadmapPlanner};
 * progress is always read from training records, never stored. Employees see
 * their own plans except rejected ones; officers review them.
 */
@Service
@RequiredArgsConstructor
@Transactional
public class RoadmapService {

    private static final int MAX_PAGE_SIZE = 100;
    private static final int GENERATIONS_PER_MINUTE = 10;

    private final LearningContextService learning;
    private final SkillGapService gaps;
    private final LearningRoadmapRepository roadmaps;
    private final EmployeeRepository employees;
    private final AiGenerationService generation;
    private final AuditService audit;
    private final RateLimiter rateLimiter;
    private final Clock clock;

    public Long generate(CurrentUser user, String employeeId, boolean guidance) {
        rateLimiter.check("generate:" + user.employeeId(), GENERATIONS_PER_MINUTE, Duration.ofMinutes(1),
                "Too many requests. Please wait a minute and try again");
        LearningContext context = learning.forEmployee(user, employeeId);
        Employee employee = employees.findWithDepartment(employeeId)
                .orElseThrow(() -> ApiException.notFound("Employee not found"));
        if (!TrainingAssignmentService.COUNTED.contains(employee.getAccountStatus())) {
            throw ApiException.conflict("This account is not active, so training cannot be planned");
        }
        RoadmapPlanner.Plan plan = RoadmapPlanner.plan(context);
        LocalDateTime now = LocalDateTime.now(clock);
        roadmaps.supersede(employeeId, now);

        LearningRoadmap roadmap = new LearningRoadmap();
        roadmap.setEmployee(employees.getReferenceById(employeeId));
        roadmap.setGeneratedBy(employees.getReferenceById(user.employeeId()));
        roadmap.setCreatedAt(now);
        roadmap.setFormulaVersion(RoadmapPlanner.FORMULA_VERSION);
        roadmap.setJobRoleName(employee.getJobRole() == null ? null : employee.getJobRole().getName());
        roadmap.setStartScore(plan.startScore());
        roadmap.setProjectedScore(plan.projectedScore());
        roadmap.setOverview(Texts.cut(plan.overview(), 2000));
        plan.targets().forEach(t -> roadmap.getTargets().add(new RoadmapTarget(t.skillId(), t.skill(),
                t.currentLevel(), t.requiredLevel(), t.projectedLevel(), t.importance())));
        int number = 0;
        for (RoadmapPlanner.PlannedStep planned : plan.steps()) {
            RoadmapStep step = new RoadmapStep();
            step.setRoadmap(roadmap);
            step.setStepNo(++number);
            step.setModuleId(planned.course().id());
            step.setModuleName(planned.course().name());
            step.setRequiresFirst(Texts.lines(planned.requiresFirst(), 3000));
            step.setPrerequisiteOnly(planned.prerequisiteOnly());
            step.setScoreAfter(planned.scoreAfter());
            step.setMilestone(Texts.cut(planned.milestone(), 2000));
            step.setOutcome(Texts.cut(planned.outcome(), 2000));
            planned.closes().forEach(c -> step.getSkills().add(new ClosedSkill(c.skillId(), c.skill(),
                    c.fromLevel(), c.toLevel(), c.importance(), c.points())));
            roadmap.getSteps().add(step);
        }
        if (guidance && !roadmap.getSteps().isEmpty()) {
            generation.expectText(roadmap.getAi());
        }
        roadmaps.saveAndFlush(roadmap);
        audit.record(user.employeeId(), AuditAction.ROADMAP_GENERATED, AuditedType.ROADMAP, roadmap.getId(),
                employeeId, roadmap.getSteps().size() + " step(s); formula " + roadmap.getFormulaVersion());
        return roadmap.getId();
    }

    /** Marks a current plan as waiting for new model text. */
    public void expectGuidance(CurrentUser user, Long roadmapId) {
        LearningRoadmap roadmap = visible(user, roadmapId);
        if (roadmap.getSupersededAt() != null) {
            throw ApiException.conflict("A newer roadmap exists");
        }
        if (roadmap.getSteps().isEmpty()) {
            throw ApiException.conflict("There is nothing to explain");
        }
        if (roadmap.getAi().getStatus() == AiStatus.PENDING) {
            throw ApiException.conflict("Guidance is already being written");
        }
        rateLimiter.check("generate:" + user.employeeId(), GENERATIONS_PER_MINUTE, Duration.ofMinutes(1),
                "Too many requests. Please wait a minute and try again");
        generation.expectText(roadmap.getAi());
    }

    @Transactional(readOnly = true)
    public RoadmapResponse get(CurrentUser user, Long roadmapId) {
        return response(user, visible(user, roadmapId));
    }

    @Transactional(readOnly = true)
    public RoadmapResponse latest(CurrentUser user, String employeeId) {
        requireAccess(user, employeeId);
        return roadmaps.findCurrent(employeeId)
                .filter(r -> user.isAdmin() || r.getStatus() != ReviewStatus.REJECTED)
                .map(r -> response(user, r))
                .orElseThrow(() -> ApiException.notFound("There is no current learning roadmap"));
    }

    @Transactional(readOnly = true)
    public PageResponse<RoadmapSummary> history(CurrentUser user, String employeeId, int page, int size) {
        requireAccess(user, employeeId);
        var request = PageRequest.of(Math.max(page, 0), Math.clamp(size, 1, MAX_PAGE_SIZE),
                Sort.by(Sort.Direction.DESC, "id"));
        var found = user.isAdmin()
                ? roadmaps.findByEmployeeEmployeeId(employeeId, request)
                : roadmaps.findByEmployeeEmployeeIdAndStatusNot(employeeId, ReviewStatus.REJECTED, request);
        return PageResponse.of(found, RoadmapService::summary);
    }

    @Transactional(readOnly = true)
    public PageResponse<RoadmapSummary> byStatus(ReviewStatus status, int page, int size) {
        var request = PageRequest.of(Math.max(page, 0), Math.clamp(size, 1, MAX_PAGE_SIZE));
        return PageResponse.of(roadmaps.findCurrentByStatus(status, request), RoadmapService::summary);
    }

    public RoadmapResponse review(CurrentUser officer, Long roadmapId, ReviewDecisionRequest request) {
        if (!officer.isAdmin()) {
            throw ApiException.forbidden("Only a reporting officer can review roadmaps");
        }
        String note = Texts.trimToNull(request.note());
        if (request.decision() == ReviewStatus.PROPOSED) {
            throw ApiException.badRequest("Choose Approved or Rejected");
        }
        if (request.decision() == ReviewStatus.REJECTED && note == null) {
            throw ApiException.badRequest("Explain why the roadmap is rejected");
        }
        if (Boolean.TRUE.equals(request.assign())) {
            throw ApiException.badRequest("Assign courses from the recommendations or the assignments screen");
        }
        LearningRoadmap roadmap = visible(officer, roadmapId);
        String employeeId = roadmap.getEmployee().getEmployeeId();
        if (officer.employeeId().equals(employeeId)) {
            throw ApiException.forbidden("You cannot review your own roadmap");
        }
        if (roadmap.getSupersededAt() != null) {
            throw ApiException.conflict("A newer roadmap exists. Review that one");
        }
        if (roadmap.getVersion() != request.version()) {
            throw ApiException.conflict("This roadmap changed after you opened it. Check it again");
        }
        roadmap.setStatus(request.decision());
        roadmap.setReviewNote(note);
        roadmap.setReviewedBy(employees.getReferenceById(officer.employeeId()));
        roadmap.setReviewedAt(LocalDateTime.now(clock));
        roadmaps.flush();
        audit.record(officer.employeeId(), AuditAction.ROADMAP_REVIEWED, AuditedType.ROADMAP, roadmapId,
                employeeId, "decision=" + request.decision() + (note == null ? "" : "; note=" + note));
        return response(officer, roadmap);
    }

    // ---------------------------------------------------------- helpers

    private void requireAccess(CurrentUser user, String employeeId) {
        if (!user.isAdmin() && !user.employeeId().equals(employeeId) || !employees.existsById(employeeId)) {
            throw ApiException.notFound("Employee not found");
        }
    }

    private LearningRoadmap visible(CurrentUser user, Long id) {
        return roadmaps.findById(id)
                .filter(r -> user.isAdmin() || r.getEmployee().getEmployeeId().equals(user.employeeId())
                        && r.getStatus() != ReviewStatus.REJECTED)
                .orElseThrow(() -> ApiException.notFound("Roadmap not found"));
    }

    private static RoadmapSummary summary(LearningRoadmap roadmap) {
        Employee employee = roadmap.getEmployee();
        return new RoadmapSummary(roadmap.getId(), employee.getEmployeeId(), employee.getName(),
                employee.getDepartment() == null ? null : employee.getDepartment().getName(),
                roadmap.getCreatedAt(), roadmap.getSupersededAt() == null, roadmap.getStatus(),
                roadmap.getSteps().size(), roadmap.getStartScore(), roadmap.getProjectedScore(),
                roadmap.getVersion());
    }

    private RoadmapResponse response(CurrentUser user, LearningRoadmap roadmap) {
        Employee employee = roadmap.getEmployee();
        String employeeId = employee.getEmployeeId();
        var now = gaps.forEmployee(user, employeeId);
        Map<Long, Integer> levels = now.skills().stream()
                .collect(Collectors.toMap(g -> g.skillId(), g -> g.currentLevel()));
        Map<Long, CourseState> states = learning.states(employeeId);
        var steps = roadmap.getSteps().stream()
                .map(s -> new RoadmapResponse.Step(s.getStepNo(), s.getModuleId(), s.getModuleName(),
                        Texts.split(s.getRequiresFirst()), s.isPrerequisiteOnly(),
                        s.getSkills().stream().map(c -> new RecommendationRunResponse.Closes(c.getSkillId(),
                                c.getSkillName(), c.getFromLevel(), c.getToLevel(), c.getImportance(),
                                c.getPoints())).toList(),
                        s.getScoreAfter(), s.getMilestone(), s.getOutcome(), s.getAiGuidance(),
                        states.getOrDefault(s.getModuleId(), CourseState.NONE)))
                .toList();
        // A skill no longer required is shown at the level it started with.
        var targets = roadmap.getTargets().stream()
                .map(t -> new RoadmapResponse.Target(t.getSkillId(), t.getSkillName(), t.getCurrentLevel(),
                        levels.getOrDefault(t.getSkillId(), t.getCurrentLevel()), t.getRequiredLevel(),
                        t.getProjectedLevel(), t.getImportance()))
                .toList();
        return new RoadmapResponse(roadmap.getId(), employeeId, employee.getName(), roadmap.getJobRoleName(),
                roadmap.getCreatedAt(), roadmap.getGeneratedBy().getEmployeeId(),
                roadmap.getGeneratedBy().getName(), roadmap.getSupersededAt() == null,
                roadmap.getFormulaVersion(), roadmap.getStartScore(), roadmap.getProjectedScore(),
                now.summary().score(),
                (int) steps.stream().filter(s -> s.progress() == CourseState.COMPLETED).count(),
                roadmap.getOverview(), NarrativeResponse.of(roadmap.getAi(), roadmap.getAiOverview()),
                roadmap.getStatus(),
                roadmap.getReviewedBy() == null ? null : roadmap.getReviewedBy().getName(),
                roadmap.getReviewedAt(), roadmap.getReviewNote(), roadmap.getVersion(), targets, steps);
    }
}
