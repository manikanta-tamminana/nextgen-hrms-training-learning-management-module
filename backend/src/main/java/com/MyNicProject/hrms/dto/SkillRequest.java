package com.MyNicProject.hrms.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SkillRequest(
        @NotBlank(message = "Name is required") @Size(max = 100) String name,
        @Size(max = 100) String category,
        @Size(max = 500) String description,
        Boolean active) {
}
