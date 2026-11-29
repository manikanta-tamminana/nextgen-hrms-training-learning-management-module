package com.MyNicProject.hrms.service;

import com.MyNicProject.hrms.entity.AuditedType;
import com.MyNicProject.hrms.entity.AuditAction;
import com.MyNicProject.hrms.dto.*;
import com.MyNicProject.hrms.entity.*;
import com.MyNicProject.hrms.exception.ApiException;
import com.MyNicProject.hrms.repository.DepartmentRepository;
import com.MyNicProject.hrms.repository.EmployeeRepository;
import com.MyNicProject.hrms.repository.JobRoleRepository;
import com.MyNicProject.hrms.repository.SearchPatterns;
import com.MyNicProject.hrms.security.CurrentUser;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

/** Employee directory and account administration. */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class EmployeeService {

    private final EmployeeRepository employees;
    private final DepartmentRepository departments;
    private final JobRoleRepository jobRoles;
    private final PasswordEncoder passwordEncoder;
    private final PasswordPolicy passwordPolicy;
    private final AuditService audit;

    @Transactional(readOnly = true)
    public PageResponse<EmployeeResponse> search(String query, Long departmentId, AccountStatus accountStatus,
                                                 Role role, Pageable pageable) {
        Specification<Employee> specification = (employee, criteria, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (query != null && !query.isBlank()) {
                String like = SearchPatterns.contains(query);
                predicates.add(cb.or(
                        cb.like(cb.lower(employee.get("name")), like, SearchPatterns.ESCAPE),
                        cb.like(cb.lower(employee.get("employeeId")), like, SearchPatterns.ESCAPE)));
            }
            if (departmentId != null) {
                predicates.add(cb.equal(employee.get("department").get("id"), departmentId));
            }
            if (accountStatus != null) {
                predicates.add(cb.equal(employee.get("accountStatus"), accountStatus));
            }
            if (role != null) {
                predicates.add(cb.equal(employee.get("role"), role));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
        return PageResponse.of(employees.findAll(specification, pageable), EmployeeResponse::from);
    }

    @Transactional(readOnly = true)
    public EmployeeResponse get(CurrentUser user, String employeeId) {
        if (!user.isAdmin() && !user.employeeId().equals(employeeId)) {
            throw ApiException.notFound("Employee not found");
        }
        return EmployeeResponse.from(require(employeeId));
    }

    public EmployeeResponse create(CurrentUser actor, EmployeeCreateRequest request) {
        String id = request.employeeId().trim();
        if (employees.existsById(id)) {
            throw ApiException.conflict("An employee with this ID already exists");
        }
        Employee employee = new Employee();
        employee.setEmployeeId(id);
        employee.setName(request.name().trim());
        employee.setDepartment(department(request.departmentId()));
        employee.setJobRole(jobRole(request.jobRoleId(), null));
        Employee saved = employees.save(employee);
        audit.record(actor.employeeId(), AuditAction.EMPLOYEE_CREATED, AuditedType.EMPLOYEE, id, id, null);
        return EmployeeResponse.from(saved);
    }

    public EmployeeResponse update(CurrentUser actor, String employeeId, EmployeeUpdateRequest request) {
        Employee employee = require(employeeId);
        String before = placement(employee);
        employee.setName(request.name().trim());
        employee.setDepartment(department(request.departmentId()));
        employee.setJobRole(jobRole(request.jobRoleId(), employee.getJobRole()));
        audit.record(actor.employeeId(), AuditAction.EMPLOYEE_UPDATED, AuditedType.EMPLOYEE, employeeId,
                employeeId, "from " + before + " to " + placement(employee));
        return EmployeeResponse.from(employee);
    }

    public EmployeeResponse approve(CurrentUser admin, String employeeId, Role role) {
        Employee employee = requireOther(admin, employeeId);
        requireStatus(employee, AccountStatus.PENDING, "Only pending registrations can be approved");
        employee.setRole(role);
        employee.setAccountStatus(AccountStatus.ACTIVE);
        audit.record(admin.employeeId(), AuditAction.ACCOUNT_APPROVED, AuditedType.EMPLOYEE, employeeId,
                employeeId, "role=" + role);
        log.info("'{}' approved '{}' as {}", admin.employeeId(), employeeId, role);
        return EmployeeResponse.from(employee);
    }

    public EmployeeResponse reject(CurrentUser admin, String employeeId) {
        Employee employee = requireOther(admin, employeeId);
        requireStatus(employee, AccountStatus.PENDING, "Only pending registrations can be rejected");
        employee.setAccountStatus(AccountStatus.REJECTED);
        employee.setPasswordHash(null);
        employee.revokeTokens();
        audit.record(admin.employeeId(), AuditAction.ACCOUNT_REJECTED, AuditedType.EMPLOYEE, employeeId,
                employeeId, null);
        log.info("'{}' rejected the registration of '{}'", admin.employeeId(), employeeId);
        return EmployeeResponse.from(employee);
    }

    /** Creates or resets a login. Also reactivates a disabled account. */
    public EmployeeResponse provision(CurrentUser admin, String employeeId, ProvisionAccountRequest request) {
        Employee employee = requireOther(admin, employeeId);
        passwordPolicy.check(employeeId, request.password());
        employee.setPasswordHash(passwordEncoder.encode(request.password()));
        employee.setRole(request.role());
        employee.setAccountStatus(AccountStatus.ACTIVE);
        employee.revokeTokens();
        audit.record(admin.employeeId(), AuditAction.ACCOUNT_PROVISIONED, AuditedType.EMPLOYEE, employeeId,
                employeeId, "role=" + request.role());
        log.info("'{}' set up a login for '{}' as {}", admin.employeeId(), employeeId, request.role());
        return EmployeeResponse.from(employee);
    }

    public EmployeeResponse disable(CurrentUser admin, String employeeId) {
        Employee employee = requireOther(admin, employeeId);
        requireStatus(employee, AccountStatus.ACTIVE, "Only active accounts can be disabled");
        employee.setAccountStatus(AccountStatus.DISABLED);
        employee.revokeTokens();
        audit.record(admin.employeeId(), AuditAction.ACCOUNT_DISABLED, AuditedType.EMPLOYEE, employeeId,
                employeeId, null);
        log.info("'{}' disabled '{}'", admin.employeeId(), employeeId);
        return EmployeeResponse.from(employee);
    }

    private static String placement(Employee employee) {
        return "department=" + (employee.getDepartment() == null ? "none" : employee.getDepartment().getName())
                + ", job role=" + (employee.getJobRole() == null ? "none" : employee.getJobRole().getName());
    }

    private Employee require(String employeeId) {
        return employees.findWithDepartment(employeeId)
                .orElseThrow(() -> ApiException.notFound("Employee not found"));
    }

    /** Administrators can not change their own access, which also keeps at least one administrator. */
    private Employee requireOther(CurrentUser admin, String employeeId) {
        if (admin.employeeId().equals(employeeId)) {
            throw ApiException.badRequest("You cannot change your own access");
        }
        return require(employeeId);
    }

    private void requireStatus(Employee employee, AccountStatus expected, String message) {
        if (employee.getAccountStatus() != expected) {
            throw ApiException.conflict(message);
        }
    }

    /** A retired job role stays on people who already have it but can not be newly given. */
    private JobRole jobRole(Long id, JobRole current) {
        if (id == null) {
            return null;
        }
        JobRole jobRole = jobRoles.findById(id).orElseThrow(() -> ApiException.badRequest("Unknown job role"));
        if (!jobRole.isActive() && (current == null || !current.getId().equals(id))) {
            throw ApiException.badRequest("This job role is no longer in use");
        }
        return jobRole;
    }

    private Department department(Long id) {
        return departments.findById(id).orElseThrow(() -> ApiException.badRequest("Unknown department"));
    }
}
