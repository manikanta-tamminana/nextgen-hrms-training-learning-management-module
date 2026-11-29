package com.MyNicProject.hrms.service;

import com.MyNicProject.hrms.config.AppProperties;
import com.MyNicProject.hrms.dto.*;
import com.MyNicProject.hrms.entity.AccountStatus;
import com.MyNicProject.hrms.entity.Department;
import com.MyNicProject.hrms.entity.Employee;
import com.MyNicProject.hrms.entity.Role;
import com.MyNicProject.hrms.exception.ApiException;
import com.MyNicProject.hrms.repository.DepartmentRepository;
import com.MyNicProject.hrms.repository.EmployeeRepository;
import com.MyNicProject.hrms.security.RateLimiter;
import com.MyNicProject.hrms.security.TokenService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.util.Locale;
import java.util.UUID;

@Slf4j
@Service
public class AuthService {

    private static final String BAD_CREDENTIALS = "Invalid employee ID or password";

    private final EmployeeRepository employees;
    private final DepartmentRepository departments;
    private final PasswordEncoder passwordEncoder;
    private final PasswordPolicy passwordPolicy;
    private final TokenService tokens;
    private final RateLimiter rateLimiter;
    private final AppProperties properties;
    /** Compared against when the account is unknown, so both cases take the same time. */
    private final String decoyHash;

    public AuthService(EmployeeRepository employees, DepartmentRepository departments,
                       PasswordEncoder passwordEncoder, PasswordPolicy passwordPolicy,
                       TokenService tokens, RateLimiter rateLimiter, AppProperties properties) {
        this.employees = employees;
        this.departments = departments;
        this.passwordEncoder = passwordEncoder;
        this.passwordPolicy = passwordPolicy;
        this.tokens = tokens;
        this.rateLimiter = rateLimiter;
        this.properties = properties;
        this.decoyHash = passwordEncoder.encode(UUID.randomUUID().toString());
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request, String clientAddress) {
        String id = request.employeeId().trim();
        rateLimiter.check("login-ip:" + clientAddress,
                properties.security().loginPerMinutePerIp(), Duration.ofMinutes(1));
        rateLimiter.check("login-id:" + id.toLowerCase(Locale.ROOT),
                properties.security().loginPerFiveMinutesPerAccount(), Duration.ofMinutes(5));

        Employee employee = employees.findWithDepartment(id).orElse(null);
        String hash = employee == null || employee.getPasswordHash() == null
                ? decoyHash : employee.getPasswordHash();
        boolean matches = passwordEncoder.matches(request.password(), hash);

        if (!matches || employee == null || employee.getPasswordHash() == null) {
            log.info("Failed sign-in from {}", clientAddress);
            throw ApiException.unauthorized(BAD_CREDENTIALS);
        }
        // Account state is only revealed to someone who knows the password.
        if (employee.getAccountStatus() == AccountStatus.PENDING) {
            throw ApiException.forbidden("Your registration is waiting for approval");
        }
        if (employee.getAccountStatus() != AccountStatus.ACTIVE) {
            throw ApiException.unauthorized(BAD_CREDENTIALS);
        }
        return session(employee);
    }

    @Transactional
    public void register(RegisterRequest request, String clientAddress) {
        rateLimiter.check("register-ip:" + clientAddress,
                properties.security().registrationsPerHourPerIp(), Duration.ofHours(1));
        String id = request.employeeId().trim();
        passwordPolicy.check(id, request.password());
        Department department = departments.findById(request.departmentId())
                .orElseThrow(() -> ApiException.badRequest("Unknown department"));

        Employee employee = employees.findById(id).orElse(null);
        if (employee == null) {
            employee = new Employee();
            employee.setEmployeeId(id);
            employee.setName(request.name().trim());
            employee.setDepartment(department);
        } else if (employee.getAccountStatus() == AccountStatus.REJECTED) {
            employee.setName(request.name().trim());
            employee.setDepartment(department);
        } else if (employee.getAccountStatus() != AccountStatus.NO_ACCOUNT) {
            throw ApiException.conflict("An account for this employee ID already exists or is awaiting approval");
        }
        // For a NO_ACCOUNT employee the directory name and department are kept.
        employee.setRole(Role.USER);
        employee.setPasswordHash(passwordEncoder.encode(request.password()));
        employee.setAccountStatus(AccountStatus.PENDING);
        employees.save(employee);
        log.info("Registration received for employee '{}'", id);
    }

    @Transactional(readOnly = true)
    public UserResponse profile(String employeeId) {
        return employees.findWithDepartment(employeeId).map(UserResponse::from)
                .orElseThrow(() -> ApiException.notFound("Employee not found"));
    }

    @Transactional
    public AuthResponse changePassword(String employeeId, ChangePasswordRequest request) {
        rateLimiter.check("password:" + employeeId, 5, Duration.ofMinutes(5));
        Employee employee = employees.findWithDepartment(employeeId)
                .orElseThrow(() -> ApiException.notFound("Employee not found"));
        if (!passwordEncoder.matches(request.currentPassword(), employee.getPasswordHash())) {
            throw ApiException.badRequest("The current password is not correct");
        }
        if (request.currentPassword().equals(request.newPassword())) {
            throw ApiException.badRequest("The new password must differ from the current one");
        }
        passwordPolicy.check(employeeId, request.newPassword());
        employee.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        employee.revokeTokens();
        log.info("Password changed for '{}'", employeeId);
        return session(employee);
    }

    private AuthResponse session(Employee employee) {
        var token = tokens.issue(employee);
        return new AuthResponse(token.value(), token.expiresAt(), UserResponse.from(employee));
    }
}
