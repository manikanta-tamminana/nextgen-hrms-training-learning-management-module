package com.MyNicProject.hrms.service;

import java.time.Clock;
import java.util.concurrent.ConcurrentHashMap;
import java.util.Map;
import com.MyNicProject.hrms.entity.AuditedType;
import com.MyNicProject.hrms.entity.AuditAction;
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
    private static final Duration KNOWN_FOR = Duration.ofDays(30);
    private static final int MAX_KNOWN_ADDRESSES = 10_000;

    private final EmployeeRepository employees;
    private final DepartmentRepository departments;
    private final PasswordEncoder passwordEncoder;
    private final PasswordPolicy passwordPolicy;
    private final TokenService tokens;
    private final RateLimiter rateLimiter;
    private final AppProperties properties;
    private final AuditService audit;
    private final Clock clock;
    /**
     * Network addresses that recently signed in to an account, with the time that
     * knowledge ends. Held in memory: after a restart it is simply learned again.
     */
    private final Map<String, Long> knownAddresses = new ConcurrentHashMap<>();
    /** Compared against when the account is unknown, so both cases take the same time. */
    private final String decoyHash;

    public AuthService(EmployeeRepository employees, DepartmentRepository departments,
                       PasswordEncoder passwordEncoder, PasswordPolicy passwordPolicy,
                       TokenService tokens, RateLimiter rateLimiter, AppProperties properties,
                       AuditService audit, Clock clock) {
        this.audit = audit;
        this.clock = clock;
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
        // Order matters: once one address is blocked it stops using up the account's allowance,
        // so a single address can not lock the owner out.
        String account = id.toLowerCase(Locale.ROOT);
        rateLimiter.check("login-pair:" + clientAddress + "|" + account,
                properties.security().loginPerFiveMinutesPerAddressAndAccount(), Duration.ofMinutes(5));
        // Guesses from many addresses are limited per account. An address that has signed in to this
        // account before is exempt, so strangers can not lock the owner out of their usual place.
        String known = clientAddress + "|" + account;
        if (knownAddresses.getOrDefault(known, 0L) <= clock.millis()) {
            rateLimiter.check("login-id:" + account,
                    properties.security().loginPerFiveMinutesPerAccount(), Duration.ofMinutes(5));
        }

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
        remember(known);
        return session(employee);
    }

    private void remember(String addressAndAccount) {
        long now = clock.millis();
        if (knownAddresses.size() >= MAX_KNOWN_ADDRESSES) {
            knownAddresses.values().removeIf(until -> until <= now);
            if (knownAddresses.size() >= MAX_KNOWN_ADDRESSES) {
                knownAddresses.clear();
            }
        }
        knownAddresses.put(addressAndAccount, now + KNOWN_FOR.toMillis());
    }

    /** Used by tests. */
    public void forgetKnownAddresses() {
        knownAddresses.clear();
    }

    @Transactional
    public void register(RegisterRequest request, String clientAddress) {
        rateLimiter.check("register-ip:" + clientAddress,
                properties.security().registrationsPerHourPerIp(), Duration.ofHours(1));
        String id = request.employeeId().trim();
        passwordPolicy.check(id, request.password());
        Department department = departments.findById(request.departmentId())
                .orElseThrow(() -> ApiException.badRequest("Unknown department"));

        // An ID the system already knows can not be claimed from the public form: the
        // reviewer would see the real employee's details beside a stranger's password.
        // The only exception is trying again after a rejected registration.
        Employee employee = employees.findById(id).orElse(null);
        if (employee != null && employee.getAccountStatus() != AccountStatus.REJECTED) {
            throw ApiException.conflict(
                    "This employee ID cannot be registered here. Ask a reporting officer to set up your sign-in");
        }
        if (employee == null) {
            employee = new Employee();
            employee.setEmployeeId(id);
        }
        employee.setName(request.name().trim());
        employee.setDepartment(department);
        employee.setRole(Role.USER);
        employee.setPasswordHash(passwordEncoder.encode(request.password()));
        employee.setAccountStatus(AccountStatus.PENDING);
        employees.save(employee);
        audit.record(id, AuditAction.ACCOUNT_REGISTERED, AuditedType.EMPLOYEE, id, id, null);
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
        audit.record(employeeId, AuditAction.PASSWORD_CHANGED, AuditedType.EMPLOYEE, employeeId, employeeId, null);
        log.info("Password changed for '{}'", employeeId);
        return session(employee);
    }

    private AuthResponse session(Employee employee) {
        var token = tokens.issue(employee);
        return new AuthResponse(token.value(), token.expiresAt(), UserResponse.from(employee));
    }
}
