package com.MyNicProject.hrms.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record TrainingModuleRequest(
        @NotBlank(message = "Name is required") @Size(max = 200) String name,
        @Size(max = 1000) String description,
        @NotNull(message = "Training type is required") Long typeId,
        Boolean active) {
}
