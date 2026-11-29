package com.MyNicProject.hrms.dto;

import com.MyNicProject.hrms.entity.TrainingStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/** The record always belongs to the signed-in employee, so no employee ID is accepted. */
public record TrainingRecordRequest(
        @NotNull(message = "Training module is required") Long moduleId,
        @NotNull(message = "Instructor is required") Long instructorId,
        @NotNull(message = "Status is required") TrainingStatus status,
        LocalDate issueDate,
        LocalDate expiryDate,
        @Size(max = 100) String certificateNumber,
        @Size(max = 2000) String remarks) {
}
