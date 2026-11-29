package com.MyNicProject.hrms.dto;

import com.MyNicProject.hrms.entity.Role;
import jakarta.validation.constraints.*;

public record ProvisionAccountRequest(
        @NotBlank(message = "Password is required")
        @Size(min = ValidationRules.PASSWORD_MIN, max = ValidationRules.PASSWORD_MAX,
                message = ValidationRules.PASSWORD_MESSAGE)
        String password,
        @NotNull(message = "Role is required") Role role) {
}
