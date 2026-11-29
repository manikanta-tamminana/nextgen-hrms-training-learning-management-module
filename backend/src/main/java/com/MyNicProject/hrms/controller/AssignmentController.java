package com.MyNicProject.hrms.controller;

import com.MyNicProject.hrms.dto.*;
import com.MyNicProject.hrms.security.CurrentUser;
import com.MyNicProject.hrms.service.TrainingAssignmentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class AssignmentController {

    private static final String ADMIN = "hasRole('ADMIN')";

    private final TrainingAssignmentService assignments;

    @GetMapping("/mandatory-training")
    @PreAuthorize(ADMIN)
    public List<MandatoryTrainingResponse> rules() {
        return assignments.rules();
    }

    @PostMapping("/mandatory-training")
    @PreAuthorize(ADMIN)
    @ResponseStatus(HttpStatus.CREATED)
    public MandatoryTrainingResponse createRule(@AuthenticationPrincipal CurrentUser officer,
                                                @Valid @RequestBody MandatoryTrainingRequest request) {
        return assignments.createRule(officer, request);
    }

    @PutMapping("/mandatory-training/{id}")
    @PreAuthorize(ADMIN)
    public MandatoryTrainingResponse updateRule(@AuthenticationPrincipal CurrentUser officer,
                                                @PathVariable Long id,
                                                @Valid @RequestBody MandatoryTrainingRequest request) {
        return assignments.updateRule(officer, id, request);
    }

    @DeleteMapping("/mandatory-training/{id}")
    @PreAuthorize(ADMIN)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteRule(@AuthenticationPrincipal CurrentUser officer, @PathVariable Long id) {
        assignments.deleteRule(officer, id);
    }

    /** Reporting officers may read anyone; employees only themselves. */
    @GetMapping("/employees/{employeeId}/training-plan")
    public TrainingPlanResponse plan(@AuthenticationPrincipal CurrentUser user, @PathVariable String employeeId) {
        return assignments.plan(user, employeeId);
    }

    @PostMapping("/enrollments")
    @ResponseStatus(HttpStatus.CREATED)
    public TrainingPlanResponse enroll(@AuthenticationPrincipal CurrentUser user,
                                       @Valid @RequestBody EnrollmentRequest request) {
        return assignments.enroll(user, request);
    }

    @DeleteMapping("/enrollments/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void cancel(@AuthenticationPrincipal CurrentUser user, @PathVariable Long id) {
        assignments.cancel(user, id);
    }

    @GetMapping("/training-compliance")
    @PreAuthorize(ADMIN)
    public ComplianceResponse compliance() {
        return assignments.compliance();
    }
}
