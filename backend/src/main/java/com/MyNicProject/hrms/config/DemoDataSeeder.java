package com.MyNicProject.hrms.config;

import com.MyNicProject.hrms.entity.*;
import com.MyNicProject.hrms.repository.*;
import com.MyNicProject.hrms.service.PasswordPolicy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Fictional sample data for demonstrations. Runs only with the "demo" profile
 * and takes the shared password from DEMO_PASSWORD, so none is stored in code.
 */
@Slf4j
@Component
@Profile("demo & !prod")
@Order(2)
@RequiredArgsConstructor
public class DemoDataSeeder implements ApplicationRunner {

    private final AppProperties properties;
    private final EmployeeRepository employees;
    private final DepartmentRepository departments;
    private final InstructorRepository instructors;
    private final TrainingModuleRepository modules;
    private final TrainingRecordRepository records;
    private final PasswordEncoder passwordEncoder;
    private final PasswordPolicy passwordPolicy;
    private final Clock clock;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        String password = properties.demo().password();
        if (password.isEmpty()) {
            log.warn("Demo profile is active but DEMO_PASSWORD is empty; no demo data created.");
            return;
        }
        if (employees.existsById("DEMO-ADMIN")) {
            return;
        }
        passwordPolicy.check("DEMO-ADMIN", password);
        String hash = passwordEncoder.encode(password);

        List<Department> allDepartments = departments.findAllByOrderByNameAsc();
        List<TrainingModule> allModules = modules.findAllByOrderByNameAsc();

        Employee admin = employee("DEMO-ADMIN", "Demo Reporting Officer", allDepartments.get(0),
                Role.ADMIN, AccountStatus.ACTIVE, hash);
        List<Employee> staff = List.of(
                employee("DEMO-101", "Asha Verma", allDepartments.get(1), Role.USER, AccountStatus.ACTIVE, hash),
                employee("DEMO-102", "Rahul Debbarma", allDepartments.get(2), Role.USER, AccountStatus.ACTIVE, hash),
                employee("DEMO-103", "Priya Nair", allDepartments.get(3), Role.USER, AccountStatus.ACTIVE, hash),
                employee("DEMO-104", "Imran Hussain", allDepartments.get(0), Role.USER, AccountStatus.ACTIVE, hash));
        employee("DEMO-105", "Sneha Paul", allDepartments.get(4), Role.USER, AccountStatus.PENDING, hash);

        List<Instructor> trainers = List.of(
                instructor("Demo Security Cell", "Information Technology"),
                instructor("Demo Finance Training Team", "Finance Department"),
                instructor("Demo Administrative Institute", "External"));

        LocalDate today = LocalDate.now(clock);
        int certificate = 1000;
        for (int i = 0; i < 18; i++) {
            TrainingRecord record = new TrainingRecord();
            record.setEmployee(staff.get(i % staff.size()));
            // Never the same person and module twice.
            record.setModule(allModules.get((i + i / staff.size()) % allModules.size()));
            record.setInstructor(trainers.get(i % trainers.size()));
            record.setCreatedAt(LocalDateTime.now(clock).minusDays(i * 9L));
            int kind = i % 6;
            if (kind != 0) {
                record.setStatus(TrainingStatus.COMPLETED);
                record.setIssueDate(today.minusDays(i * 9L + 3));
                record.setCertificateNumber("DEMO-CERT-" + (++certificate));
            }
            if (kind >= 3) {
                record.setApprovalStatus(ApprovalStatus.APPROVED);
                record.setReviewedBy(admin);
                record.setReviewedAt(LocalDateTime.now(clock).minusDays(i));
            }
            if (kind == 4) {
                record.setExpiryDate(today.plusDays(30));
            }
            if (kind == 5) {
                record.setIssueDate(today.minusDays(400));
                record.setExpiryDate(today.minusDays(35));
            }
            if (kind == 2 && i > 6) {
                record.setApprovalStatus(ApprovalStatus.INVALID);
                record.setAdminRemarks("The uploaded certificate is not legible.");
                record.setReviewedBy(admin);
                record.setReviewedAt(LocalDateTime.now(clock).minusDays(1));
            }
            records.save(record);
        }
        log.info("Demo data created (accounts DEMO-ADMIN and DEMO-101 to DEMO-105).");
    }

    private Employee employee(String id, String name, Department department, Role role,
                              AccountStatus status, String passwordHash) {
        Employee employee = new Employee();
        employee.setEmployeeId(id);
        employee.setName(name);
        employee.setDepartment(department);
        employee.setRole(role);
        employee.setAccountStatus(status);
        employee.setPasswordHash(passwordHash);
        return employees.save(employee);
    }

    private Instructor instructor(String name, String organization) {
        return instructors.findByNameIgnoreCase(name).orElseGet(() -> {
            Instructor instructor = new Instructor();
            instructor.setName(name);
            instructor.setOrganization(organization);
            return instructors.save(instructor);
        });
    }
}
