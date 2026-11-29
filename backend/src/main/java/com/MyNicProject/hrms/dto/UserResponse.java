package com.MyNicProject.hrms.dto;

import com.MyNicProject.hrms.entity.Employee;
import com.MyNicProject.hrms.entity.Role;

public record UserResponse(String employeeId, String name, Role role, Long departmentId, String department) {

    public static UserResponse from(Employee employee) {
        var department = employee.getDepartment();
        return new UserResponse(employee.getEmployeeId(), employee.getName(), employee.getRole(),
                department == null ? null : department.getId(),
                department == null ? null : department.getName());
    }
}
