package com.MyNicProject.hrms.dto;

import com.MyNicProject.hrms.entity.ReviewStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/**
 * @param version the version that was on screen, so a decision never applies to something changed since
 * @param assign  recommendations only: also enroll the employee when approving
 * @param dueDate used with {@code assign}; optional
 */
public record ReviewDecisionRequest(
        @NotNull(message = "Choose Approved or Rejected") ReviewStatus decision,
        @Size(max = 500, message = "Keep the note under 500 characters") String note,
        @NotNull(message = "Version is required") Long version,
        Boolean assign,
        LocalDate dueDate) {
}
