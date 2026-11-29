package com.MyNicProject.hrms.service;

import com.MyNicProject.hrms.entity.AuditedType;
import com.MyNicProject.hrms.entity.AuditAction;
import com.MyNicProject.hrms.dto.SkillProfileResponse;
import com.MyNicProject.hrms.entity.Employee;
import com.MyNicProject.hrms.entity.EmployeeSkill;
import com.MyNicProject.hrms.entity.Skill;
import com.MyNicProject.hrms.exception.ApiException;
import com.MyNicProject.hrms.repository.*;
import com.MyNicProject.hrms.security.CurrentUser;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Skill profiles. Employees see and rate only themselves. Reporting officers see
 * everyone and verify levels, but never their own.
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class EmployeeSkillService {

    private final EmployeeRepository employees;
    private final SkillRepository skills;
    private final SkillRequirementRepository requirements;
    private final EmployeeSkillRepository ratings;
    private final ModuleSkillRepository moduleSkills;
    private final AuditService audit;
    private final Clock clock;

    @Transactional(readOnly = true)
    public SkillProfileResponse profile(CurrentUser user, String employeeId) {
        return build(visible(user, employeeId));
    }

    public SkillProfileResponse rateSelf(CurrentUser user, String employeeId, Long skillId, Integer level) {
        Employee employee = visible(user, employeeId);
        if (!user.employeeId().equals(employeeId)) {
            throw ApiException.forbidden("Only the employee can give a self-rating");
        }
        change(employee, skillId, level, rating -> {
            rating.setSelfLevel(level);
            rating.setSelfRatedAt(level == null ? null : LocalDateTime.now(clock));
        });
        return build(employee);
    }

    public SkillProfileResponse verify(CurrentUser officer, String employeeId, Long skillId, Integer level) {
        if (!officer.isAdmin()) {
            throw ApiException.forbidden("Only a reporting officer can verify skill levels");
        }
        if (officer.employeeId().equals(employeeId)) {
            throw ApiException.forbidden("You cannot verify your own skill level");
        }
        Employee employee = visible(officer, employeeId);
        change(employee, skillId, level, rating -> {
            rating.setVerifiedLevel(level);
            rating.setVerifiedBy(level == null ? null : employees.getReferenceById(officer.employeeId()));
            rating.setVerifiedAt(level == null ? null : LocalDateTime.now(clock));
        });
        audit.record(officer.employeeId(), AuditAction.SKILL_VERIFIED, AuditedType.EMPLOYEE, employeeId,
                employeeId, "skill=" + skillId + "; level=" + (level == null ? "removed" : level));
        log.info("'{}' set the verified level of skill {} for '{}' to {}",
                officer.employeeId(), skillId, employeeId, level);
        return build(employee);
    }

    private void change(Employee employee, Long skillId, Integer level,
                        java.util.function.Consumer<EmployeeSkill> update) {
        Skill skill = skills.findById(skillId).orElseThrow(() -> ApiException.notFound("Skill not found"));
        if (level != null && !skill.isActive()) {
            throw ApiException.badRequest("This skill is no longer in use");
        }
        EmployeeSkill rating = ratings
                .findByEmployeeEmployeeIdAndSkillId(employee.getEmployeeId(), skillId).orElse(null);
        if (rating == null) {
            if (level == null) {
                return;
            }
            rating = new EmployeeSkill();
            rating.setEmployee(employee);
            rating.setSkill(skill);
        }
        update.accept(rating);
        if (rating.getSelfLevel() == null && rating.getVerifiedLevel() == null) {
            ratings.delete(rating);
        } else {
            ratings.save(rating);
        }
        ratings.flush();
    }

    private SkillProfileResponse build(Employee employee) {
        var department = employee.getDepartment();
        var jobRole = employee.getJobRole();
        var lines = SkillProfileCalculator.combine(
                requirements.findApplicable(department == null ? null : department.getId(),
                        jobRole == null ? null : jobRole.getId()),
                ratings.findActiveForEmployee(employee.getEmployeeId()),
                moduleSkills.findEvidence(employee.getEmployeeId(), LocalDate.now(clock)));
        return new SkillProfileResponse(employee.getEmployeeId(), employee.getName(),
                department == null ? null : department.getName(),
                jobRole == null ? null : jobRole.getName(), lines);
    }

    /** Someone else's profile is reported as missing to employees. */
    private Employee visible(CurrentUser user, String employeeId) {
        if (!user.isAdmin() && !user.employeeId().equals(employeeId)) {
            throw ApiException.notFound("Employee not found");
        }
        return employees.findWithDepartment(employeeId)
                .orElseThrow(() -> ApiException.notFound("Employee not found"));
    }
}
