package com.MyNicProject.hrms.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/** At least one of {@code departmentId} and {@code jobRoleId} is needed. */
public record SkillRequirementRequest(
        @NotNull(message = "Skill is required") Long skillId,
        Long departmentId,
        Long jobRoleId,
        @NotNull(message = "Level is required")
        @Min(value = SkillLevels.MIN, message = SkillLevels.MESSAGE)
        @Max(value = SkillLevels.MAX, message = SkillLevels.MESSAGE) Integer requiredLevel,
        @NotNull(message = "Importance is required")
        @Min(value = 1, message = "Importance must be from 1 to 3")
        @Max(value = 3, message = "Importance must be from 1 to 3") Integer importance) {
}
