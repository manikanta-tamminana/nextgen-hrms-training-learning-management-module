package com.MyNicProject.hrms.config;

import com.MyNicProject.hrms.entity.Enrollment;
import com.MyNicProject.hrms.entity.JobRole;
import com.MyNicProject.hrms.entity.MandatoryTraining;
import com.MyNicProject.hrms.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;

/** Fictional rules and enrollments for demonstrations, added only while there are none. */
@Slf4j
@Component
@Profile("demo & !prod")
@Order(4)
@RequiredArgsConstructor
public class DemoAssignmentSeeder implements ApplicationRunner {

    private final MandatoryTrainingRepository rules;
    private final EnrollmentRepository enrollments;
    private final EmployeeRepository employees;
    private final TrainingModuleRepository modules;
    private final JobRoleRepository jobRoles;
    private final Clock clock;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (!employees.existsById("DEMO-ADMIN") || rules.count() > 0 || enrollments.count() > 0) {
            return;
        }
        LocalDate today = LocalDate.now(clock);
        rule("Cyber Security Awareness", null, 30, today);
        rule("Data Privacy Compliance", "Records Officer", 60, today);
        rule("Financial Rules & Procedures", "Accounts Officer", 45, today);
        // One enrollment is already late, so the overdue state can be seen.
        enroll("DEMO-102", "RTI Act Compliance", today.minusDays(5), "DEMO-ADMIN");
        enroll("DEMO-103", "Office Automation & e-Office", today.plusDays(14), "DEMO-ADMIN");
        enroll("DEMO-101", "Leave & Attendance Rules", null, "DEMO-101");
        log.info("Demo training rules and enrollments created.");
    }

    private void rule(String moduleName, String jobRoleName, int days, LocalDate start) {
        JobRole role = jobRoleName == null ? null : jobRoles.findAllByOrderByNameAsc().stream()
                .filter(r -> r.getName().equals(jobRoleName)).findFirst().orElse(null);
        if (jobRoleName != null && role == null) {
            return;
        }
        modules.findByNameIgnoreCase(moduleName).ifPresent(module -> {
            MandatoryTraining rule = new MandatoryTraining();
            rule.setModule(module);
            rule.setJobRole(role);
            rule.setDueWithinDays(days);
            rule.setStartDate(start);
            rules.save(rule);
        });
    }

    private void enroll(String employeeId, String moduleName, LocalDate due, String assignedBy) {
        var employee = employees.findById(employeeId);
        var officer = employees.findById(assignedBy);
        var module = modules.findByNameIgnoreCase(moduleName);
        if (employee.isPresent() && officer.isPresent() && module.isPresent()) {
            Enrollment enrollment = new Enrollment();
            enrollment.setEmployee(employee.get());
            enrollment.setModule(module.get());
            enrollment.setDueDate(due);
            enrollment.setAssignedBy(officer.get());
            enrollments.save(enrollment);
        }
    }
}
