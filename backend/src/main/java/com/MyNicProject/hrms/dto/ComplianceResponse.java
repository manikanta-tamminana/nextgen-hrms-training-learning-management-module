package com.MyNicProject.hrms.dto;

import java.time.LocalDate;
import java.util.List;

/**
 * Completion across active employees and those without a login.
 *
 * @param assignments           one per employee and assigned module
 * @param employeesWithMandatory people who have at least one mandatory module
 * @param employeesCompliant     of those, people who completed every mandatory module
 * @param overdueList            the oldest overdue items, limited in number
 */
public record ComplianceResponse(
        long assignments, long completed, long mandatoryAssignments, long mandatoryCompleted,
        long employeesWithMandatory, long employeesCompliant, long overdue,
        List<Group> byModule, List<Group> byDepartment, List<Overdue> overdueList) {

    public record Group(String name, long assigned, long completed, long overdue) {
    }

    public record Overdue(String employeeId, String name, String department, String module,
                          LocalDate dueDate, boolean mandatory) {
    }
}
