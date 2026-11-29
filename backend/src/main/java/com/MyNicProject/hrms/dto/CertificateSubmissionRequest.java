package com.MyNicProject.hrms.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record CertificateSubmissionRequest(
        @NotBlank(message = "Certificate number is required") @Size(max = 100) String certificateNumber,
        @NotNull(message = "Issue date is required") LocalDate issueDate,
        LocalDate expiryDate,
        @Size(max = 2000) String remarks) {
}
