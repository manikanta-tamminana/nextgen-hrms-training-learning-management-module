package com.MyNicProject.hrms.service;

import com.MyNicProject.hrms.dto.SkillProfileResponse;
import com.MyNicProject.hrms.entity.ApprovalStatus;
import com.MyNicProject.hrms.entity.ModulePrerequisite;
import com.MyNicProject.hrms.entity.ModuleSkill;
import com.MyNicProject.hrms.entity.TrainingStatus;
import com.MyNicProject.hrms.learning.Course;
import com.MyNicProject.hrms.learning.CourseState;
import com.MyNicProject.hrms.learning.LearningContext;
import com.MyNicProject.hrms.repository.*;
import com.MyNicProject.hrms.security.CurrentUser;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

/** Gathers the data that recommendations and roadmaps are based on. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class LearningContextService {

    private final EmployeeSkillService profiles;
    private final TrainingAssignmentService assignments;
    private final TrainingModuleRepository modules;
    private final ModuleSkillRepository moduleSkills;
    private final ModulePrerequisiteRepository prerequisites;
    private final TrainingRecordRepository records;
    private final Clock clock;

    /** @throws com.MyNicProject.hrms.exception.ApiException 404 if the caller may not see this person */
    public LearningContext forEmployee(CurrentUser user, String employeeId) {
        // The profile applies the access rule.
        SkillProfileResponse profile = profiles.profile(user, employeeId);
        Map<Long, Integer> levels = profile.skills().stream()
                .collect(Collectors.toMap(SkillProfileResponse.Line::skillId,
                        SkillProfileResponse.Line::currentLevel));
        Set<Long> assigned = assignments.plan(user, employeeId).items().stream()
                .map(line -> line.moduleId())
                .collect(Collectors.toSet());
        return new LearningContext(SkillGapCalculator.assess(profile.skills()), levels, states(employeeId),
                assigned, catalog());
    }

    /** Where this person stands with each course they have a record for. */
    public Map<Long, CourseState> states(String employeeId) {
        LocalDate today = LocalDate.now(clock);
        Map<Long, CourseState> states = new HashMap<>();
        for (RecordState record : records.findStates(employeeId)) {
            CourseState state = state(record, today);
            // With several records for one course the first state in the enum wins.
            states.merge(record.moduleId(), state, (a, b) -> a.ordinal() <= b.ordinal() ? a : b);
        }
        return states;
    }

    private static CourseState state(RecordState record, LocalDate today) {
        if (record.approvalStatus() == ApprovalStatus.INVALID) {
            return CourseState.CORRECTION_NEEDED;
        }
        if (record.status() == TrainingStatus.IN_PROGRESS) {
            return CourseState.IN_PROGRESS;
        }
        if (record.approvalStatus() == ApprovalStatus.WAITING) {
            return CourseState.UNDER_REVIEW;
        }
        return record.expiryDate() == null || !record.expiryDate().isBefore(today)
                ? CourseState.COMPLETED : CourseState.NONE;
    }

    /** Every course with the active skills it teaches and the courses advised before it. */
    public Map<Long, Course> catalog() {
        Map<Long, Map<Long, Integer>> teaches = moduleSkills.findAllOfActiveSkills().stream()
                .collect(Collectors.groupingBy(link -> link.getModule().getId(),
                        Collectors.toMap(link -> link.getSkill().getId(), ModuleSkill::getLevelTaught)));
        Map<Long, List<Long>> requires = prerequisites.findAllWithModules().stream()
                .collect(Collectors.groupingBy(link -> link.getModule().getId(),
                        Collectors.mapping((ModulePrerequisite link) -> link.getPrerequisite().getId(),
                                Collectors.toList())));
        Map<Long, Course> catalog = new LinkedHashMap<>();
        modules.findAllByOrderByNameAsc().forEach(module -> catalog.put(module.getId(), new Course(
                module.getId(), module.getName(), module.getDescription(), module.isActive(),
                teaches.getOrDefault(module.getId(), Map.of()),
                requires.getOrDefault(module.getId(), List.of()))));
        return catalog;
    }
}
