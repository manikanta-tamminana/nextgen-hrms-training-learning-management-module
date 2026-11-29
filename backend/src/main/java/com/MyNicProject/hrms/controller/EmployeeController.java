package com.MyNicProject.hrms.controller;

import com.MyNicProject.hrms.dto.*;
import com.MyNicProject.hrms.entity.AccountStatus;
import com.MyNicProject.hrms.entity.Role;
import com.MyNicProject.hrms.security.CurrentUser;
import com.MyNicProject.hrms.service.EmployeeService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/employees")
@RequiredArgsConstructor
public class EmployeeController {

    private final EmployeeService employees;

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public PageResponse<EmployeeResponse> search(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) Long departmentId,
            @RequestParam(required = false) AccountStatus accountStatus,
            @RequestParam(required = false) Role role,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "asc") String direction) {
        Sort.Direction order = "desc".equalsIgnoreCase(direction) ? Sort.Direction.DESC : Sort.Direction.ASC;
        return employees.search(q, departmentId, accountStatus, role,
                PageRequest.of(Math.max(page, 0), Math.clamp(size, 1, 100),
                        Sort.by(order, "name").and(Sort.by("employeeId"))));
    }

    /** Administrators may read anyone; employees only themselves. */
    @GetMapping("/{employeeId}")
    public EmployeeResponse get(@AuthenticationPrincipal CurrentUser user, @PathVariable String employeeId) {
        return employees.get(user, employeeId);
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.CREATED)
    public EmployeeResponse create(@AuthenticationPrincipal CurrentUser admin,
                                   @Valid @RequestBody EmployeeCreateRequest request) {
        return employees.create(admin, request);
    }

    @PutMapping("/{employeeId}")
    @PreAuthorize("hasRole('ADMIN')")
    public EmployeeResponse update(@AuthenticationPrincipal CurrentUser admin,
                                   @PathVariable String employeeId,
                                   @Valid @RequestBody EmployeeUpdateRequest request) {
        return employees.update(admin, employeeId, request);
    }

    @PostMapping("/{employeeId}/approve")
    @PreAuthorize("hasRole('ADMIN')")
    public EmployeeResponse approve(@AuthenticationPrincipal CurrentUser admin, @PathVariable String employeeId,
                                    @Valid @RequestBody ApproveAccountRequest request) {
        return employees.approve(admin, employeeId, request.role());
    }

    @PostMapping("/{employeeId}/reject")
    @PreAuthorize("hasRole('ADMIN')")
    public EmployeeResponse reject(@AuthenticationPrincipal CurrentUser admin, @PathVariable String employeeId) {
        return employees.reject(admin, employeeId);
    }

    @PutMapping("/{employeeId}/account")
    @PreAuthorize("hasRole('ADMIN')")
    public EmployeeResponse provision(@AuthenticationPrincipal CurrentUser admin, @PathVariable String employeeId,
                                      @Valid @RequestBody ProvisionAccountRequest request) {
        return employees.provision(admin, employeeId, request);
    }

    @PostMapping("/{employeeId}/disable")
    @PreAuthorize("hasRole('ADMIN')")
    public EmployeeResponse disable(@AuthenticationPrincipal CurrentUser admin, @PathVariable String employeeId) {
        return employees.disable(admin, employeeId);
    }
}
