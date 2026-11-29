package com.MyNicProject.hrms.dto;

import jakarta.validation.constraints.*;

public record EmployeeCreateRequest(
        @NotBlank(message = "Employee ID is required")
        @Pattern(regexp = ValidationRules.EMPLOYEE_ID_PATTERN, message = ValidationRules.EMPLOYEE_ID_MESSAGE)
        String employeeId,
        @NotBlank(message = "Name is required") @Size(max = 150) String name,
        @NotNull(message = "Department is required") Long departmentId,
        Long jobRoleId) {
}
