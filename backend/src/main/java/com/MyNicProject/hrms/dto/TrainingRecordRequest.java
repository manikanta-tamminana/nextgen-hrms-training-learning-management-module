package com.MyNicProject.hrms.dto;

import com.MyNicProject.hrms.entity.TrainingStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/**
 * @param employeeId whose record this is, honoured only for reporting officers; leave
 *                   empty for your own. For everyone else it is ignored.
 */
public record TrainingRecordRequest(
        @NotNull(message = "Training module is required") Long moduleId,
        @NotNull(message = "Instructor is required") Long instructorId,
        @NotNull(message = "Status is required") TrainingStatus status,
        LocalDate issueDate,
        LocalDate expiryDate,
        @Size(max = 100) String certificateNumber,
        @Size(max = 2000) String remarks,
        @Size(max = 255) String employeeId) {
}
