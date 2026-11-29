package com.MyNicProject.hrms.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/** A missing employee ID means "myself". */
public record EnrollmentRequest(
        @Size(max = 50) String employeeId,
        @NotNull(message = "Training module is required") Long moduleId,
        LocalDate dueDate) {
}
