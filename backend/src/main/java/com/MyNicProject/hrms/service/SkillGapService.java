package com.MyNicProject.hrms.service;

import com.MyNicProject.hrms.dto.OrganisationGapResponse;
import com.MyNicProject.hrms.dto.PageResponse;
import com.MyNicProject.hrms.dto.SkillCandidateResponse;
import com.MyNicProject.hrms.dto.SkillGapResponse;
import com.MyNicProject.hrms.dto.SkillProfileResponse;
import com.MyNicProject.hrms.entity.Employee;
import com.MyNicProject.hrms.entity.EmployeeSkill;
import com.MyNicProject.hrms.entity.SkillRequirement;
import com.MyNicProject.hrms.exception.ApiException;
import com.MyNicProject.hrms.repository.*;
import com.MyNicProject.hrms.security.CurrentUser;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Skill gaps, worked out from current data each time they are requested. Employees
 * see only their own; organisation figures are for reporting officers.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SkillGapService {

    private final EmployeeSkillService profiles;
    private final EmployeeRepository employees;
    private final SkillRequirementRepository requirements;
    private final EmployeeSkillRepository ratings;
    private final ModuleSkillRepository moduleSkills;
    private final SkillRepository skills;
    private final Clock clock;

    public SkillGapResponse forEmployee(CurrentUser user, String employeeId) {
        // The profile applies the access rule: someone else's is reported as missing.
        SkillProfileResponse profile = profiles.profile(user, employeeId);
        var assessment = SkillGapCalculator.assess(profile.skills());
        return new SkillGapResponse(profile.employeeId(), profile.name(), profile.department(), profile.jobRole(),
                assessment.summary(), assessment.skills());
    }

    /**
     * @param departmentId limit to one department, or null
     * @param jobRoleId    limit to one job role, or null
     */
    public OrganisationGapResponse organisation(CurrentUser user, Long departmentId, Long jobRoleId) {
        return SkillGapCalculator.organisation(subjects(user, departmentId, jobRoleId));
    }

    /** People who need this skill, those furthest below first. Reporting officers only. */
    public PageResponse<SkillCandidateResponse> candidates(CurrentUser user, Long skillId, boolean includeMet,
                                                           int page, int size) {
        if (!skills.existsById(skillId)) {
            throw ApiException.notFound("Skill not found");
        }
        List<SkillCandidateResponse> all = subjects(user, null, null).stream()
                .flatMap(subject -> subject.assessment().skills().stream()
                        .filter(g -> g.skillId().equals(skillId) && (includeMet || g.gap() > 0))
                        .map(g -> new SkillCandidateResponse(subject.employeeId(), subject.name(),
                                subject.department(), subject.jobRole(), g.requiredLevel(), g.currentLevel(),
                                g.gap(), g.importance(), g.gapPoints(), g.evidence())))
                .sorted(Comparator.comparingInt(SkillCandidateResponse::gapPoints).reversed()
                        .thenComparing(SkillCandidateResponse::name, String.CASE_INSENSITIVE_ORDER)
                        .thenComparing(SkillCandidateResponse::employeeId))
                .toList();
        int length = Math.clamp(size, 1, 100);
        int number = Math.max(page, 0);
        int from = (int) Math.min((long) number * length, all.size());
        return new PageResponse<>(all.subList(from, Math.min(from + length, all.size())), number, length,
                all.size(), (all.size() + length - 1) / length);
    }

    /**
     * Every counted employee with their assessment. Loads everything once and works in
     * memory: fine for one organisation, not for very large ones.
     */
    public List<SkillGapCalculator.Subject> subjects(CurrentUser user, Long departmentId, Long jobRoleId) {
        // Checked here as well as on the endpoints, because the assistant calls this service directly.
        if (!user.isAdmin()) {
            throw ApiException.forbidden("Only a reporting officer can see organisation figures");
        }
        var counted = TrainingAssignmentService.COUNTED;
        List<SkillRequirement> allRequirements = requirements.findAllWithDetails().stream()
                .filter(r -> r.getSkill().isActive())
                .toList();
        var ratingsByEmployee = ratings.findActiveByAccountStatuses(counted).stream()
                .collect(Collectors.groupingBy(r -> r.getEmployee().getEmployeeId()));
        var trainingByEmployee = moduleSkills.findEvidenceByAccountStatuses(counted, LocalDate.now(clock)).stream()
                .collect(Collectors.groupingBy(EmployeeTrainingEvidence::employeeId,
                        Collectors.mapping(EmployeeTrainingEvidence::evidence, Collectors.toList())));

        return employees.findByAccountStatuses(counted).stream()
                .filter(e -> departmentId == null
                        || e.getDepartment() != null && departmentId.equals(e.getDepartment().getId()))
                .filter(e -> jobRoleId == null
                        || e.getJobRole() != null && jobRoleId.equals(e.getJobRole().getId()))
                .map(e -> subject(e, allRequirements, ratingsByEmployee, trainingByEmployee))
                .toList();
    }

    private static SkillGapCalculator.Subject subject(
            Employee employee, List<SkillRequirement> allRequirements,
            Map<String, List<EmployeeSkill>> ratings,
            Map<String, List<TrainingEvidence>> training) {
        var department = employee.getDepartment();
        var jobRole = employee.getJobRole();
        Long departmentId = department == null ? null : department.getId();
        Long jobRoleId = jobRole == null ? null : jobRole.getId();
        var lines = SkillProfileCalculator.combine(
                allRequirements.stream().filter(r -> r.appliesTo(departmentId, jobRoleId)).toList(),
                ratings.getOrDefault(employee.getEmployeeId(), List.of()),
                training.getOrDefault(employee.getEmployeeId(), List.of()));
        return new SkillGapCalculator.Subject(employee.getEmployeeId(), employee.getName(), departmentId,
                department == null ? null : department.getName(),
                jobRole == null ? null : jobRole.getName(),
                SkillGapCalculator.assess(lines));
    }
}
