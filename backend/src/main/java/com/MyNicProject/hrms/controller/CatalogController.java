package com.MyNicProject.hrms.controller;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import com.MyNicProject.hrms.security.CurrentUser;
import com.MyNicProject.hrms.dto.*;
import com.MyNicProject.hrms.service.CatalogService;
import com.MyNicProject.hrms.service.ModulePrerequisiteService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Any signed-in user can read reference data; only administrators can change it. */
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class CatalogController {

    private static final String ADMIN = "hasRole('ADMIN')";

    private final CatalogService catalog;
    private final ModulePrerequisiteService prerequisites;

    @GetMapping("/public/departments")
    public List<DepartmentOption> departmentOptions() {
        return catalog.departmentOptions();
    }

    @GetMapping("/departments")
    public List<DepartmentResponse> departments() {
        return catalog.departments();
    }

    @PostMapping("/departments")
    @PreAuthorize(ADMIN)
    @ResponseStatus(HttpStatus.CREATED)
    public DepartmentResponse createDepartment(@Valid @RequestBody NamedItemRequest request) {
        return catalog.createDepartment(request);
    }

    @PutMapping("/departments/{id}")
    @PreAuthorize(ADMIN)
    public DepartmentResponse updateDepartment(@PathVariable Long id, @Valid @RequestBody NamedItemRequest request) {
        return catalog.updateDepartment(id, request);
    }

    @DeleteMapping("/departments/{id}")
    @PreAuthorize(ADMIN)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteDepartment(@PathVariable Long id) {
        catalog.deleteDepartment(id);
    }

    @GetMapping("/training-types")
    public List<TrainingTypeResponse> trainingTypes() {
        return catalog.trainingTypes();
    }

    @PostMapping("/training-types")
    @PreAuthorize(ADMIN)
    @ResponseStatus(HttpStatus.CREATED)
    public TrainingTypeResponse createTrainingType(@Valid @RequestBody NamedItemRequest request) {
        return catalog.createTrainingType(request);
    }

    @PutMapping("/training-types/{id}")
    @PreAuthorize(ADMIN)
    public TrainingTypeResponse updateTrainingType(@PathVariable Long id,
                                                   @Valid @RequestBody NamedItemRequest request) {
        return catalog.updateTrainingType(id, request);
    }

    @DeleteMapping("/training-types/{id}")
    @PreAuthorize(ADMIN)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteTrainingType(@PathVariable Long id) {
        catalog.deleteTrainingType(id);
    }

    @GetMapping("/instructors")
    public List<InstructorResponse> instructors(@AuthenticationPrincipal CurrentUser user) {
        return catalog.instructors(user.isAdmin());
    }

    @PostMapping("/instructors")
    @PreAuthorize(ADMIN)
    @ResponseStatus(HttpStatus.CREATED)
    public InstructorResponse createInstructor(@Valid @RequestBody InstructorRequest request) {
        return catalog.createInstructor(request);
    }

    @PutMapping("/instructors/{id}")
    @PreAuthorize(ADMIN)
    public InstructorResponse updateInstructor(@PathVariable Long id,
                                               @Valid @RequestBody InstructorRequest request) {
        return catalog.updateInstructor(id, request);
    }

    @DeleteMapping("/instructors/{id}")
    @PreAuthorize(ADMIN)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteInstructor(@PathVariable Long id) {
        catalog.deleteInstructor(id);
    }

    @GetMapping("/training-modules")
    public List<TrainingModuleResponse> modules() {
        return catalog.modules();
    }

    @PostMapping("/training-modules")
    @PreAuthorize(ADMIN)
    @ResponseStatus(HttpStatus.CREATED)
    public TrainingModuleResponse createModule(@Valid @RequestBody TrainingModuleRequest request) {
        return catalog.createModule(request);
    }

    @PutMapping("/training-modules/{id}")
    @PreAuthorize(ADMIN)
    public TrainingModuleResponse updateModule(@PathVariable Long id,
                                               @Valid @RequestBody TrainingModuleRequest request) {
        return catalog.updateModule(id, request);
    }

    @DeleteMapping("/training-modules/{id}")
    @PreAuthorize(ADMIN)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteModule(@PathVariable Long id) {
        catalog.deleteModule(id);
    }

    @GetMapping("/training-modules/{moduleId}/prerequisites")
    public List<PrerequisiteResponse> prerequisites(@PathVariable Long moduleId) {
        return prerequisites.list(moduleId);
    }

    @PutMapping("/training-modules/{moduleId}/prerequisites")
    @PreAuthorize(ADMIN)
    public List<PrerequisiteResponse> replacePrerequisites(@AuthenticationPrincipal CurrentUser officer,
                                                           @PathVariable Long moduleId,
                                                           @Valid @RequestBody PrerequisitesRequest request) {
        return prerequisites.replace(officer, moduleId, request);
    }
}
