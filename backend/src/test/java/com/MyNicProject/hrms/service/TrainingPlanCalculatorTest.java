package com.MyNicProject.hrms.service;

import com.MyNicProject.hrms.dto.TrainingPlanResponse.Line;
import com.MyNicProject.hrms.entity.*;
import com.MyNicProject.hrms.repository.RecordState;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static com.MyNicProject.hrms.entity.AssignmentStatus.*;
import static org.junit.jupiter.api.Assertions.*;

class TrainingPlanCalculatorTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 6, 30);

    private final Department finance = department(1);
    private final TrainingModule security = module(1, "Security");
    private final Employee employee = employee(finance, LocalDate.of(2026, 1, 1));

    @Test
    void rulesApplyOnlyToTheirTarget() {
        MandatoryTraining everyone = rule(security, null, null, 30, LocalDate.of(2026, 6, 1));
        MandatoryTraining mine = rule(module(2, "Finance"), finance, null, 30, TODAY);
        MandatoryTraining otherDepartment = rule(module(3, "Other"), department(9), null, 30, TODAY);
        MandatoryTraining otherJob = rule(module(4, "Job"), null, jobRole(5), 30, TODAY);
        MandatoryTraining inactive = rule(module(5, "Off"), null, null, 30, TODAY);
        inactive.setActive(false);

        List<Line> lines = plan(List.of(everyone, mine, otherDepartment, otherJob, inactive), List.of(), List.of());

        assertEquals(List.of("Security", "Finance"), lines.stream().map(Line::module).toList());
    }

    @Test
    void thePeriodStartsOnTheLaterOfRuleAndJoiningDay() {
        Employee newcomer = employee(finance, LocalDate.of(2026, 6, 20));
        MandatoryTraining old = rule(security, null, null, 15, LocalDate.of(2026, 1, 1));

        Line line = TrainingPlanCalculator.plan(newcomer, List.of(old), List.of(), List.of(), TODAY).get(0);

        assertEquals(LocalDate.of(2026, 7, 5), line.dueDate());
        assertEquals(NOT_STARTED, line.status());
    }

    @Test
    void mergesSourcesAndKeepsTheEarliestDate() {
        List<Line> lines = plan(
                List.of(rule(security, null, null, 90, LocalDate.of(2026, 6, 1)),
                        rule(security, finance, null, 60, LocalDate.of(2026, 6, 1))),
                List.of(enrollment(security, LocalDate.of(2026, 7, 10))), List.of());

        assertEquals(1, lines.size());
        assertTrue(lines.get(0).mandatory());
        assertEquals(LocalDate.of(2026, 7, 10), lines.get(0).dueDate());
        assertNotNull(lines.get(0).enrollmentId());
    }

    @Test
    void statusFollowsTheAgreedOrder() {
        LocalDate past = TODAY.minusDays(1);
        RecordState approved = record(1, TrainingStatus.COMPLETED, ApprovalStatus.APPROVED, null);
        RecordState waiting = record(2, TrainingStatus.COMPLETED, ApprovalStatus.WAITING, null);
        RecordState rejected = record(3, TrainingStatus.COMPLETED, ApprovalStatus.INVALID, null);
        RecordState started = record(4, TrainingStatus.IN_PROGRESS, ApprovalStatus.WAITING, null);

        assertEquals(COMPLETED, status(past, approved, waiting, rejected, started));
        assertEquals(UNDER_REVIEW, status(past, waiting, rejected, started));
        assertEquals(OVERDUE, status(past, rejected, started));
        assertEquals(OVERDUE, status(past));
        assertEquals(CORRECTION_NEEDED, status(TODAY, rejected, started));
        assertEquals(IN_PROGRESS, status(TODAY, started));
        assertEquals(NOT_STARTED, status(null));
    }

    @Test
    void anExpiredCertificateNoLongerCounts() {
        RecordState lastDay = record(1, TrainingStatus.COMPLETED, ApprovalStatus.APPROVED, TODAY);
        RecordState lapsed = record(2, TrainingStatus.COMPLETED, ApprovalStatus.APPROVED, TODAY.minusDays(1));

        assertEquals(COMPLETED, status(TODAY.minusDays(9), lastDay));
        Line line = plan(List.of(), List.of(enrollment(security, TODAY.minusDays(9))), List.of(lapsed)).get(0);
        assertEquals(OVERDUE, line.status());
        assertEquals(TODAY.minusDays(1), line.expiredOn());
    }

    private AssignmentStatus status(LocalDate due, RecordState... records) {
        return plan(List.of(), List.of(enrollment(security, due)), List.of(records)).get(0).status();
    }

    private List<Line> plan(List<MandatoryTraining> rules, List<Enrollment> enrollments, List<RecordState> records) {
        return TrainingPlanCalculator.plan(employee, rules, enrollments, records, TODAY);
    }

    private static RecordState record(long id, TrainingStatus status, ApprovalStatus approval, LocalDate expiry) {
        return new RecordState(id, "E-1", 1L, status, approval, expiry);
    }

    private static Department department(long id) {
        Department department = new Department();
        department.setId(id);
        return department;
    }

    private static JobRole jobRole(long id) {
        JobRole role = new JobRole();
        role.setId(id);
        return role;
    }

    private static TrainingModule module(long id, String name) {
        TrainingModule module = new TrainingModule();
        module.setId(id);
        module.setName(name);
        module.setType(new TrainingType());
        return module;
    }

    private static Employee employee(Department department, LocalDate joined) {
        Employee employee = new Employee();
        employee.setEmployeeId("E-1");
        employee.setName("Employee");
        employee.setDepartment(department);
        employee.setCreatedAt(joined.atStartOfDay());
        return employee;
    }

    private static MandatoryTraining rule(TrainingModule module, Department department, JobRole role,
                                          int days, LocalDate start) {
        MandatoryTraining rule = new MandatoryTraining();
        rule.setModule(module);
        rule.setDepartment(department);
        rule.setJobRole(role);
        rule.setDueWithinDays(days);
        rule.setStartDate(start);
        return rule;
    }

    private Enrollment enrollment(TrainingModule module, LocalDate due) {
        Enrollment enrollment = new Enrollment();
        enrollment.setId(10L);
        enrollment.setModule(module);
        enrollment.setEmployee(employee);
        enrollment.setAssignedBy(employee);
        enrollment.setDueDate(due);
        return enrollment;
    }
}
