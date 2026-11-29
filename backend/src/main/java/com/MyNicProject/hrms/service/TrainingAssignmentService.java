package com.MyNicProject.hrms.service;

import com.MyNicProject.hrms.entity.AuditedType;
import com.MyNicProject.hrms.entity.AuditAction;
import com.MyNicProject.hrms.dto.*;
import com.MyNicProject.hrms.dto.ComplianceResponse.Group;
import com.MyNicProject.hrms.dto.ComplianceResponse.Overdue;
import com.MyNicProject.hrms.dto.TrainingPlanResponse.Line;
import com.MyNicProject.hrms.entity.*;
import com.MyNicProject.hrms.exception.ApiException;
import com.MyNicProject.hrms.repository.*;
import com.MyNicProject.hrms.security.CurrentUser;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/** Mandatory training rules, enrollments, training plans and completion figures. */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class TrainingAssignmentService {

    /** People who are expected to train: staff with a login or in the directory without one. */
    static final Set<AccountStatus> COUNTED = EnumSet.of(AccountStatus.ACTIVE, AccountStatus.NO_ACCOUNT);
    private static final int OVERDUE_LIMIT = 200;

    private final MandatoryTrainingRepository rules;
    private final EnrollmentRepository enrollments;
    private final TrainingRecordRepository records;
    private final TrainingModuleRepository modules;
    private final EmployeeRepository employees;
    private final DepartmentRepository departments;
    private final JobRoleRepository jobRoles;
    private final AuditService audit;
    private final Clock clock;

    // ---------------------------------------------------------- rules

    @Transactional(readOnly = true)
    public List<MandatoryTrainingResponse> rules() {
        return rules.findAllWithDetails().stream().map(MandatoryTrainingResponse::from).toList();
    }

    public MandatoryTrainingResponse createRule(CurrentUser officer, MandatoryTrainingRequest request) {
        MandatoryTraining rule = new MandatoryTraining();
        rule.setCreatedBy(employees.getReferenceById(officer.employeeId()));
        rule.setCreatedAt(LocalDateTime.now(clock));
        apply(rule, request);
        MandatoryTraining saved = rules.save(rule);
        audit.record(officer.employeeId(), AuditAction.TRAINING_RULE_CREATED, AuditedType.TRAINING_RULE,
                saved.getId(), null, describe(saved));
        return MandatoryTrainingResponse.from(saved);
    }

    public MandatoryTrainingResponse updateRule(CurrentUser officer, Long id, MandatoryTrainingRequest request) {
        MandatoryTraining rule = rule(id);
        apply(rule, request);
        audit.record(officer.employeeId(), AuditAction.TRAINING_RULE_UPDATED, AuditedType.TRAINING_RULE,
                id, null, describe(rule));
        return MandatoryTrainingResponse.from(rule);
    }

    public void deleteRule(CurrentUser officer, Long id) {
        MandatoryTraining rule = rule(id);
        String description = describe(rule);
        rules.delete(rule);
        audit.record(officer.employeeId(), AuditAction.TRAINING_RULE_DELETED, AuditedType.TRAINING_RULE,
                id, null, description);
    }

    private static String describe(MandatoryTraining rule) {
        return "module=" + rule.getModule().getName()
                + "; department=" + (rule.getDepartment() == null ? "all" : rule.getDepartment().getName())
                + "; job role=" + (rule.getJobRole() == null ? "all" : rule.getJobRole().getName())
                + "; days=" + rule.getDueWithinDays() + "; active=" + rule.isActive();
    }

    private void apply(MandatoryTraining rule, MandatoryTrainingRequest request) {
        boolean duplicate = rules.findByModuleId(request.moduleId()).stream()
                .anyMatch(other -> !other.getId().equals(rule.getId())
                        && Objects.equals(other.getDepartment() == null ? null : other.getDepartment().getId(),
                        request.departmentId())
                        && Objects.equals(other.getJobRole() == null ? null : other.getJobRole().getId(),
                        request.jobRoleId()));
        if (duplicate) {
            throw ApiException.conflict("There is already a rule for this module and target");
        }
        TrainingModule module = modules.findById(request.moduleId())
                .orElseThrow(() -> ApiException.badRequest("Unknown training module"));
        boolean newModule = rule.getModule() == null || !rule.getModule().getId().equals(module.getId());
        if (newModule && !module.isActive()) {
            throw ApiException.badRequest("This training module is no longer offered");
        }
        rule.setModule(module);
        rule.setDepartment(request.departmentId() == null ? null
                : departments.findById(request.departmentId())
                .orElseThrow(() -> ApiException.badRequest("Unknown department")));
        rule.setJobRole(request.jobRoleId() == null ? null
                : jobRoles.findById(request.jobRoleId())
                .orElseThrow(() -> ApiException.badRequest("Unknown job role")));
        rule.setDueWithinDays(request.dueWithinDays());
        LocalDate start = request.startDate() != null ? request.startDate()
                : rule.getStartDate() != null ? rule.getStartDate() : today();
        rule.setStartDate(start);
        rule.setActive(request.active() == null || request.active());
    }

    // ---------------------------------------------------------- plans and enrollments

    @Transactional(readOnly = true)
    public TrainingPlanResponse plan(CurrentUser user, String employeeId) {
        if (!user.isAdmin() && !user.employeeId().equals(employeeId)) {
            throw ApiException.notFound("Employee not found");
        }
        return planFor(employee(employeeId));
    }

    public TrainingPlanResponse enroll(CurrentUser user, EnrollmentRequest request) {
        String employeeId = request.employeeId() == null || request.employeeId().isBlank()
                ? user.employeeId() : request.employeeId().trim();
        if (!user.isAdmin() && !user.employeeId().equals(employeeId)) {
            throw ApiException.forbidden("You can only enroll yourself");
        }
        Employee employee = employee(employeeId);
        if (!COUNTED.contains(employee.getAccountStatus())) {
            throw ApiException.conflict("This account is not active, so training cannot be assigned");
        }
        TrainingModule module = modules.findById(request.moduleId())
                .orElseThrow(() -> ApiException.badRequest("Unknown training module"));
        if (!module.isActive()) {
            throw ApiException.badRequest("This training module is no longer offered");
        }
        if (request.dueDate() != null && request.dueDate().isBefore(today())) {
            throw ApiException.badRequest("The due date cannot be in the past");
        }
        if (enrollments.existsByEmployeeEmployeeIdAndModuleId(employeeId, module.getId())) {
            throw ApiException.conflict("Already enrolled in this module");
        }
        LocalDate today = today();
        boolean certified = records.findStates(employeeId).stream()
                .anyMatch(r -> r.moduleId().equals(module.getId())
                        && r.status() == TrainingStatus.COMPLETED
                        && r.approvalStatus() == ApprovalStatus.APPROVED
                        && (r.expiryDate() == null || !r.expiryDate().isBefore(today)));
        if (certified) {
            throw ApiException.conflict("A valid certificate for this module is already held");
        }
        Enrollment enrollment = new Enrollment();
        enrollment.setEmployee(employee);
        enrollment.setModule(module);
        enrollment.setDueDate(request.dueDate());
        enrollment.setAssignedBy(employee(user.employeeId()));
        enrollment.setCreatedAt(LocalDateTime.now(clock));
        enrollments.saveAndFlush(enrollment);
        audit.record(user.employeeId(), AuditAction.ENROLLMENT_CREATED, AuditedType.ENROLLMENT, enrollment.getId(),
                employeeId, "module=" + module.getName() + "; due=" + request.dueDate());
        log.info("'{}' enrolled '{}' in module {}", user.employeeId(), employeeId, module.getId());
        return planFor(employee);
    }

    /** Officers cancel any enrollment; employees only ones they chose themselves. */
    public void cancel(CurrentUser user, Long enrollmentId) {
        Enrollment enrollment = enrollments.findById(enrollmentId)
                .filter(e -> user.isAdmin() || e.getEmployee().getEmployeeId().equals(user.employeeId()))
                .orElseThrow(() -> ApiException.notFound("Enrollment not found"));
        if (!user.isAdmin() && !enrollment.isSelfChosen()) {
            throw ApiException.forbidden("Only a reporting officer can cancel assigned training");
        }
        audit.record(user.employeeId(), AuditAction.ENROLLMENT_CANCELLED, AuditedType.ENROLLMENT, enrollmentId,
                enrollment.getEmployee().getEmployeeId(), "module=" + enrollment.getModule().getName());
        enrollments.delete(enrollment);
        log.info("'{}' cancelled enrollment {}", user.employeeId(), enrollmentId);
    }

    private TrainingPlanResponse planFor(Employee employee) {
        String id = employee.getEmployeeId();
        // Rules reach only people who are expected to train; their own enrollments always show.
        List<MandatoryTraining> applicable = COUNTED.contains(employee.getAccountStatus())
                ? rules.findAllWithDetails() : List.of();
        return new TrainingPlanResponse(id, employee.getName(), TrainingPlanCalculator.plan(
                employee, applicable, enrollments.findForEmployee(id), records.findStates(id), today()));
    }

    // ---------------------------------------------------------- compliance

    /** Works through everyone in memory: fine for one organisation, not for very large ones. */
    @Transactional(readOnly = true)
    public ComplianceResponse compliance() {
        List<MandatoryTraining> allRules = rules.findAllWithDetails();
        Map<String, List<Enrollment>> enrolled = enrollments.findAllWithDetails().stream()
                .collect(Collectors.groupingBy(e -> e.getEmployee().getEmployeeId()));
        Map<String, List<RecordState>> held = records.findStates(null).stream()
                .collect(Collectors.groupingBy(RecordState::employeeId));
        LocalDate today = today();

        Tally total = new Tally();
        Tally mandatory = new Tally();
        Map<String, Tally> byModule = new TreeMap<>();
        Map<String, Tally> byDepartment = new TreeMap<>();
        List<Overdue> overdue = new ArrayList<>();
        long withMandatory = 0;
        long compliant = 0;

        for (Employee employee : employees.findByAccountStatuses(COUNTED)) {
            String id = employee.getEmployeeId();
            String department = employee.getDepartment() == null
                    ? "No department" : employee.getDepartment().getName();
            List<Line> lines = TrainingPlanCalculator.plan(employee, allRules,
                    enrolled.getOrDefault(id, List.of()), held.getOrDefault(id, List.of()), today);
            for (Line line : lines) {
                total.add(line);
                byModule.computeIfAbsent(line.module(), name -> new Tally()).add(line);
                byDepartment.computeIfAbsent(department, name -> new Tally()).add(line);
                if (line.mandatory()) {
                    mandatory.add(line);
                }
                if (line.status() == AssignmentStatus.OVERDUE) {
                    overdue.add(new Overdue(id, employee.getName(), department, line.module(),
                            line.dueDate(), line.mandatory()));
                }
            }
            if (lines.stream().anyMatch(Line::mandatory)) {
                withMandatory++;
                if (lines.stream().filter(Line::mandatory)
                        .allMatch(line -> line.status() == AssignmentStatus.COMPLETED)) {
                    compliant++;
                }
            }
        }
        overdue.sort(Comparator.comparing(Overdue::dueDate).thenComparing(Overdue::name));
        return new ComplianceResponse(total.assigned, total.completed, mandatory.assigned, mandatory.completed,
                withMandatory, compliant, total.overdue, groups(byModule), groups(byDepartment),
                overdue.stream().limit(OVERDUE_LIMIT).toList());
    }

    private static List<Group> groups(Map<String, Tally> tallies) {
        return tallies.entrySet().stream()
                .map(e -> new Group(e.getKey(), e.getValue().assigned, e.getValue().completed, e.getValue().overdue))
                .toList();
    }

    private static final class Tally {
        private long assigned;
        private long completed;
        private long overdue;

        private void add(Line line) {
            assigned++;
            if (line.status() == AssignmentStatus.COMPLETED) {
                completed++;
            } else if (line.status() == AssignmentStatus.OVERDUE) {
                overdue++;
            }
        }
    }

    // ---------------------------------------------------------- helpers

    private MandatoryTraining rule(Long id) {
        return rules.findById(id).orElseThrow(() -> ApiException.notFound("Rule not found"));
    }

    private Employee employee(String id) {
        return employees.findWithDepartment(id).orElseThrow(() -> ApiException.notFound("Employee not found"));
    }

    private LocalDate today() {
        return LocalDate.now(clock);
    }
}
