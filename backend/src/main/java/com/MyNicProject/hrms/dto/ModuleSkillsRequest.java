package com.MyNicProject.hrms.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/** The complete list of skills a module teaches; it replaces the previous list. */
public record ModuleSkillsRequest(
        @NotNull(message = "Skills are required") @Size(max = 20, message = "At most 20 skills per module")
        List<@Valid @NotNull Item> skills) {

    public record Item(
            @NotNull(message = "Skill is required") Long skillId,
            @NotNull(message = "Level is required")
            @Min(value = SkillLevels.MIN, message = SkillLevels.MESSAGE)
            @Max(value = SkillLevels.MAX, message = SkillLevels.MESSAGE) Integer level) {
    }
}
