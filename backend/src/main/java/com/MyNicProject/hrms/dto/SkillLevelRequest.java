package com.MyNicProject.hrms.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

/** A null level removes the rating. */
public record SkillLevelRequest(
        @Min(value = SkillLevels.MIN, message = SkillLevels.MESSAGE)
        @Max(value = SkillLevels.MAX, message = SkillLevels.MESSAGE) Integer level) {
}
