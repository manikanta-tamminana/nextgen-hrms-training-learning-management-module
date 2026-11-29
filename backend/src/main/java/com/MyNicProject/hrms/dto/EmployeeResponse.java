package com.MyNicProject.hrms.dto;

import com.MyNicProject.hrms.entity.AccountStatus;
import com.MyNicProject.hrms.entity.Employee;
import com.MyNicProject.hrms.entity.Role;

import java.time.LocalDateTime;

public record EmployeeResponse(String employeeId, String name, Long departmentId, String department,
                               Long jobRoleId, String jobRole, Role role, AccountStatus accountStatus, LocalDateTime createdAt) {

    public static EmployeeResponse from(Employee employee) {
        var department = employee.getDepartment();
        var jobRole = employee.getJobRole();
        return new EmployeeResponse(employee.getEmployeeId(), employee.getName(),
                department == null ? null : department.getId(),
                department == null ? null : department.getName(),
                jobRole == null ? null : jobRole.getId(),
                jobRole == null ? null : jobRole.getName(),
                employee.getRole(), employee.getAccountStatus(), employee.getCreatedAt());
    }
}
