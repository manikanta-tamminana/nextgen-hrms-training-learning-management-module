package com.MyNicProject.hrms.service;

import com.MyNicProject.hrms.dto.ComplianceResponse;
import com.MyNicProject.hrms.dto.OrganisationGapResponse;
import com.MyNicProject.hrms.dto.OrganisationGapResponse.DepartmentGap;
import com.MyNicProject.hrms.dto.SkillGapResponse.Gap;
import com.MyNicProject.hrms.dto.WorkforceMetricsResponse;
import com.MyNicProject.hrms.dto.WorkforceMetricsResponse.*;
import com.MyNicProject.hrms.entity.AccountStatus;
import com.MyNicProject.hrms.entity.EmployeeSkill;
import com.MyNicProject.hrms.learning.Course;
import com.MyNicProject.hrms.repository.*;
import com.MyNicProject.hrms.security.CurrentUser;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Organisation-wide figures, calculated from current data. Reporting officers only. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class WorkforceMetricsService {

    private final SkillGapService gaps;
    private final TrainingAssignmentService assignments;
    private final LearningContextService learning;
    private final EmployeeRepository employees;
    private final EmployeeSkillRepository ratings;
    private final TrainingRecordRepository records;

    public WorkforceMetricsResponse metrics(CurrentUser user) {
        // Throws for anyone who is not a reporting officer, before anything else is read.
        List<SkillGapCalculator.Subject> subjects = gaps.subjects(user, null, null);
        OrganisationGapResponse organisation = SkillGapCalculator.organisation(subjects);
        Map<Long, Course> catalog = learning.catalog();

        Map<AccountStatus, Long> byStatus = new EnumMap<>(AccountStatus.class);
        for (AccountStatus status : AccountStatus.values()) {
            byStatus.put(status, employees.countByAccountStatus(status));
        }
        List<DepartmentGap> byCoverage = organisation.departments().stream()
                .filter(d -> d.coverage() != null)
                .sorted(Comparator.comparingDouble(DepartmentGap::coverage)
                        .thenComparing(DepartmentGap::department,
                                Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER)))
                .toList();
        return new WorkforceMetricsResponse(byStatus, organisation.totals(), organisation.departments(), byCoverage,
                organisation.skills(), distribution(subjects), impact(subjects, catalog),
                shortfalls(subjects, catalog), training(), followUp(catalog),
                List.of("Skills with no verified level or approved training count as level 0. "
                                + "Check coverage before reading a gap score.",
                        "Training follow-up shows what officers verified after a certificate. "
                                + "It does not prove that the course caused the level."));
    }

    private static List<SkillDistribution> distribution(List<SkillGapCalculator.Subject> subjects) {
        Map<Long, int[]> counts = new HashMap<>();
        Map<Long, String> names = new HashMap<>();
        for (var subject : subjects) {
            for (Gap gap : subject.assessment().skills()) {
                counts.computeIfAbsent(gap.skillId(), id -> new int[6])[gap.currentLevel()]++;
                names.put(gap.skillId(), gap.skill());
            }
        }
        return counts.entrySet().stream()
                .map(e -> new SkillDistribution(e.getKey(), names.get(e.getKey()),
                        Arrays.stream(e.getValue()).sum(), Arrays.stream(e.getValue()).boxed().toList()))
                .sorted(Comparator.comparing(SkillDistribution::skill, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    private static List<CourseImpact> impact(List<SkillGapCalculator.Subject> subjects, Map<Long, Course> catalog) {
        return catalog.values().stream()
                .filter(Course::active)
                .map(course -> {
                    int points = 0;
                    int helped = 0;
                    for (var subject : subjects) {
                        int own = subject.assessment().skills().stream()
                                .mapToInt(g -> Math.max(0, Math.min(course.teaches().getOrDefault(g.skillId(), 0),
                                        g.requiredLevel()) - g.currentLevel()) * g.importance())
                                .sum();
                        points += own;
                        helped += own > 0 ? 1 : 0;
                    }
                    return new CourseImpact(course.id(), course.name(), points, helped);
                })
                .filter(c -> c.gapPoints() > 0)
                .sorted(Comparator.comparingInt(CourseImpact::gapPoints).reversed()
                        .thenComparing(Comparator.comparingInt(CourseImpact::employeesHelped).reversed())
                        .thenComparing(CourseImpact::module))
                .toList();
    }

    private static List<CourseShortfall> shortfalls(List<SkillGapCalculator.Subject> subjects,
                                                    Map<Long, Course> catalog) {
        Map<Long, Integer> best = new HashMap<>();
        catalog.values().stream().filter(Course::active)
                .forEach(c -> c.teaches().forEach((skill, level) -> best.merge(skill, level, Math::max)));
        return subjects.stream()
                .flatMap(s -> s.assessment().skills().stream())
                .filter(g -> g.gap() > 0 && best.getOrDefault(g.skillId(), 0) < g.requiredLevel()
                        && g.currentLevel() >= best.getOrDefault(g.skillId(), 0))
                .collect(Collectors.groupingBy(Gap::skillId))
                .values().stream()
                .map(list -> new CourseShortfall(list.get(0).skillId(), list.get(0).skill(), list.size(),
                        best.get(list.get(0).skillId())))
                .sorted(Comparator.comparingInt(CourseShortfall::employeesAffected).reversed()
                        .thenComparing(CourseShortfall::skill))
                .toList();
    }

    private Training training() {
        ComplianceResponse all = assignments.compliance();
        List<Completion> modules = all.byModule().stream()
                .map(WorkforceMetricsService::completion)
                .sorted(Comparator.comparingDouble(Completion::percentCompleted)
                        .thenComparing(Comparator.comparingLong(Completion::assigned).reversed())
                        .thenComparing(Completion::name))
                .toList();
        return new Training(all.employeesWithMandatory(), all.employeesCompliant(),
                SkillGapCalculator.percent(all.employeesCompliant(), all.employeesWithMandatory()),
                all.mandatoryAssignments(), all.mandatoryCompleted(),
                SkillGapCalculator.percent(all.mandatoryCompleted(), all.mandatoryAssignments()), all.overdue(),
                modules, all.byDepartment().stream().map(WorkforceMetricsService::completion).toList());
    }

    private static Completion completion(ComplianceResponse.Group group) {
        // Groups exist only where something was assigned.
        return new Completion(group.name(), group.assigned(), group.completed(),
                SkillGapCalculator.percent(group.completed(), group.assigned()), group.overdue());
    }

    private List<FollowUp> followUp(Map<Long, Course> catalog) {
        Map<String, Map<Long, EmployeeSkill>> verified = ratings
                .findActiveByAccountStatuses(TrainingAssignmentService.COUNTED).stream()
                .filter(r -> r.getVerifiedLevel() != null && r.getVerifiedAt() != null)
                .collect(Collectors.groupingBy(r -> r.getEmployee().getEmployeeId(),
                        Collectors.toMap(r -> r.getSkill().getId(), Function.identity())));
        Map<Long, int[]> tallies = new HashMap<>();
        for (ApprovedCompletion done : records.findApprovedCompletions()) {
            Course course = catalog.get(done.moduleId());
            if (course == null || course.teaches().isEmpty()) {
                continue;
            }
            int[] tally = tallies.computeIfAbsent(course.id(), id -> new int[3]);
            tally[0]++;
            Map<Long, EmployeeSkill> own = verified.getOrDefault(done.employeeId(), Map.of());
            // Counted once per completion: checked if any taught skill was verified later.
            List<Map.Entry<Long, Integer>> checked = course.teaches().entrySet().stream()
                    .filter(t -> own.containsKey(t.getKey())
                            && own.get(t.getKey()).getVerifiedAt().toLocalDate().isAfter(done.issueDate()))
                    .toList();
            if (!checked.isEmpty()) {
                tally[1]++;
                if (checked.stream().allMatch(t -> own.get(t.getKey()).getVerifiedLevel() >= t.getValue())) {
                    tally[2]++;
                }
            }
        }
        return tallies.entrySet().stream()
                .map(e -> new FollowUp(e.getKey(), catalog.get(e.getKey()).name(), e.getValue()[0],
                        e.getValue()[1], e.getValue()[2]))
                .sorted(Comparator.comparing(FollowUp::module))
                .toList();
    }
}
