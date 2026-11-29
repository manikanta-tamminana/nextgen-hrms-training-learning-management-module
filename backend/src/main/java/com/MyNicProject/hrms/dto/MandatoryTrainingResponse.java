package com.MyNicProject.hrms.dto;

import com.MyNicProject.hrms.entity.MandatoryTraining;

import java.time.LocalDate;

public record MandatoryTrainingResponse(Long id, Long moduleId, String module, Long departmentId, String department,
                                        Long jobRoleId, String jobRole, int dueWithinDays, LocalDate startDate,
                                        boolean active) {

    public static MandatoryTrainingResponse from(MandatoryTraining rule) {
        var department = rule.getDepartment();
        var jobRole = rule.getJobRole();
        return new MandatoryTrainingResponse(rule.getId(), rule.getModule().getId(), rule.getModule().getName(),
                department == null ? null : department.getId(),
                department == null ? null : department.getName(),
                jobRole == null ? null : jobRole.getId(),
                jobRole == null ? null : jobRole.getName(),
                rule.getDueWithinDays(), rule.getStartDate(), rule.isActive());
    }
}
