package com.MyNicProject.hrms.controller;

import com.MyNicProject.hrms.dto.*;
import com.MyNicProject.hrms.security.CurrentUser;
import com.MyNicProject.hrms.service.EmployeeSkillService;
import com.MyNicProject.hrms.service.SkillCatalogService;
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
public class SkillController {

    private static final String ADMIN = "hasRole('ADMIN')";

    private final SkillCatalogService catalog;
    private final EmployeeSkillService profiles;

    @GetMapping("/job-roles")
    public List<JobRoleResponse> jobRoles() {
        return catalog.jobRoles();
    }

    @PostMapping("/job-roles")
    @PreAuthorize(ADMIN)
    @ResponseStatus(HttpStatus.CREATED)
    public JobRoleResponse createJobRole(@Valid @RequestBody NamedItemRequest request) {
        return catalog.createJobRole(request);
    }

    @PutMapping("/job-roles/{id}")
    @PreAuthorize(ADMIN)
    public JobRoleResponse updateJobRole(@PathVariable Long id, @Valid @RequestBody NamedItemRequest request) {
        return catalog.updateJobRole(id, request);
    }

    @DeleteMapping("/job-roles/{id}")
    @PreAuthorize(ADMIN)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteJobRole(@PathVariable Long id) {
        catalog.deleteJobRole(id);
    }

    @GetMapping("/skills")
    public List<SkillResponse> skills() {
        return catalog.skills();
    }

    @PostMapping("/skills")
    @PreAuthorize(ADMIN)
    @ResponseStatus(HttpStatus.CREATED)
    public SkillResponse createSkill(@Valid @RequestBody SkillRequest request) {
        return catalog.createSkill(request);
    }

    @PutMapping("/skills/{id}")
    @PreAuthorize(ADMIN)
    public SkillResponse updateSkill(@PathVariable Long id, @Valid @RequestBody SkillRequest request) {
        return catalog.updateSkill(id, request);
    }

    @DeleteMapping("/skills/{id}")
    @PreAuthorize(ADMIN)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteSkill(@PathVariable Long id) {
        catalog.deleteSkill(id);
    }

    @GetMapping("/skill-requirements")
    @PreAuthorize(ADMIN)
    public List<SkillRequirementResponse> requirements() {
        return catalog.requirements();
    }

    @PostMapping("/skill-requirements")
    @PreAuthorize(ADMIN)
    @ResponseStatus(HttpStatus.CREATED)
    public SkillRequirementResponse createRequirement(@Valid @RequestBody SkillRequirementRequest request) {
        return catalog.createRequirement(request);
    }

    @PutMapping("/skill-requirements/{id}")
    @PreAuthorize(ADMIN)
    public SkillRequirementResponse updateRequirement(@PathVariable Long id,
                                                      @Valid @RequestBody SkillRequirementRequest request) {
        return catalog.updateRequirement(id, request);
    }

    @DeleteMapping("/skill-requirements/{id}")
    @PreAuthorize(ADMIN)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteRequirement(@PathVariable Long id) {
        catalog.deleteRequirement(id);
    }

    @GetMapping("/training-modules/{moduleId}/skills")
    public List<ModuleSkillResponse> moduleSkills(@PathVariable Long moduleId) {
        return catalog.moduleSkills(moduleId);
    }

    @PutMapping("/training-modules/{moduleId}/skills")
    @PreAuthorize(ADMIN)
    public List<ModuleSkillResponse> replaceModuleSkills(@PathVariable Long moduleId,
                                                         @Valid @RequestBody ModuleSkillsRequest request) {
        return catalog.replaceModuleSkills(moduleId, request);
    }

    /** Reporting officers may read anyone; employees only themselves. */
    @GetMapping("/employees/{employeeId}/skills")
    public SkillProfileResponse profile(@AuthenticationPrincipal CurrentUser user,
                                        @PathVariable String employeeId) {
        return profiles.profile(user, employeeId);
    }

    @PutMapping("/employees/{employeeId}/skills/{skillId}/self")
    public SkillProfileResponse rateSelf(@AuthenticationPrincipal CurrentUser user,
                                         @PathVariable String employeeId, @PathVariable Long skillId,
                                         @Valid @RequestBody SkillLevelRequest request) {
        return profiles.rateSelf(user, employeeId, skillId, request.level());
    }

    @PutMapping("/employees/{employeeId}/skills/{skillId}/verified")
    @PreAuthorize(ADMIN)
    public SkillProfileResponse verify(@AuthenticationPrincipal CurrentUser officer,
                                       @PathVariable String employeeId, @PathVariable Long skillId,
                                       @Valid @RequestBody SkillLevelRequest request) {
        return profiles.verify(officer, employeeId, skillId, request.level());
    }
}
