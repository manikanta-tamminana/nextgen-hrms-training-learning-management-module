package com.MyNicProject.hrms.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record TrainingRecordUpdateRequest(
        @NotNull(message = "Training module is required") Long moduleId,
        @NotNull(message = "Instructor is required") Long instructorId,
        LocalDate issueDate,
        LocalDate expiryDate,
        @Size(max = 100) String certificateNumber,
        @Size(max = 2000) String remarks) {
}
