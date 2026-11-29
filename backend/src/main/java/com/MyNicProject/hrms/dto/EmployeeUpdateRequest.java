package com.MyNicProject.hrms.dto;

import jakarta.validation.constraints.*;

public record EmployeeUpdateRequest(
        @NotBlank(message = "Name is required") @Size(max = 150) String name,
        @NotNull(message = "Department is required") Long departmentId,
        Long jobRoleId) {
}
