package com.MyNicProject.hrms.controller;

import com.MyNicProject.hrms.dto.OrganisationGapResponse;
import com.MyNicProject.hrms.dto.SkillGapResponse;
import com.MyNicProject.hrms.security.CurrentUser;
import com.MyNicProject.hrms.service.SkillGapService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class SkillGapController {

    private final SkillGapService gaps;

    /** Reporting officers may read anyone; employees only themselves. */
    @GetMapping("/employees/{employeeId}/skill-gaps")
    public SkillGapResponse forEmployee(@AuthenticationPrincipal CurrentUser user,
                                        @PathVariable String employeeId) {
        return gaps.forEmployee(user, employeeId);
    }

    @GetMapping("/skill-gaps")
    @PreAuthorize("hasRole('ADMIN')")
    public OrganisationGapResponse organisation(@AuthenticationPrincipal CurrentUser user,
                                                @RequestParam(required = false) Long departmentId,
                                                @RequestParam(required = false) Long jobRoleId) {
        return gaps.organisation(user, departmentId, jobRoleId);
    }
}
