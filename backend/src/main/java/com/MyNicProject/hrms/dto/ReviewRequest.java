package com.MyNicProject.hrms.dto;

import com.MyNicProject.hrms.entity.ApprovalStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ReviewRequest(
        @NotNull(message = "Decision is required") ApprovalStatus decision,
        @Size(max = 2000) String remarks) {
}
