package com.MyNicProject.hrms.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record LoginRequest(
        @NotBlank(message = "Employee ID is required") @Size(max = 50) String employeeId,
        @NotBlank(message = "Password is required") @Size(max = 72) String password) {
}
