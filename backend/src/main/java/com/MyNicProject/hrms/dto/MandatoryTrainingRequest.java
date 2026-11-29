package com.MyNicProject.hrms.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

/** Without a department and a job role the rule applies to everyone. A null start date means today. */
public record MandatoryTrainingRequest(
        @NotNull(message = "Training module is required") Long moduleId,
        Long departmentId,
        Long jobRoleId,
        @NotNull(message = "Number of days is required")
        @Min(value = 1, message = "Days must be from 1 to 365")
        @Max(value = 365, message = "Days must be from 1 to 365") Integer dueWithinDays,
        LocalDate startDate,
        Boolean active) {
}
