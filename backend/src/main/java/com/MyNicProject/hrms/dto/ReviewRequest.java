package com.MyNicProject.hrms.dto;

import com.MyNicProject.hrms.entity.ApprovalStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ReviewRequest(
        @NotNull(message = "Decision is required") ApprovalStatus decision,
        @Size(max = 2000) String remarks,
        // The version of the record the reviewer was looking at.
        @NotNull(message = "Record version is required") Long version) {
}
