package com.MyNicProject.hrms.controller;

import com.MyNicProject.hrms.dto.*;
import com.MyNicProject.hrms.entity.ReviewStatus;
import com.MyNicProject.hrms.security.CurrentUser;
import com.MyNicProject.hrms.service.RoadmapGuidanceService;
import com.MyNicProject.hrms.service.RoadmapService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/** Not transactional: a roadmap is saved first, and only then is model text requested for it. */
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class RoadmapController {

    private final RoadmapService roadmaps;
    private final RoadmapGuidanceService guidance;

    @PostMapping("/employees/{employeeId}/roadmaps")
    @ResponseStatus(HttpStatus.CREATED)
    public RoadmapResponse generate(@AuthenticationPrincipal CurrentUser user, @PathVariable String employeeId,
                                    @RequestParam(name = "guidance", defaultValue = "true") boolean withGuidance) {
        Long id = roadmaps.generate(user, employeeId, withGuidance);
        guidance.request(id, user.employeeId());
        return roadmaps.get(user, id);
    }

    @GetMapping("/employees/{employeeId}/roadmaps")
    public PageResponse<RoadmapSummary> history(@AuthenticationPrincipal CurrentUser user,
                                                @PathVariable String employeeId,
                                                @RequestParam(defaultValue = "0") int page,
                                                @RequestParam(defaultValue = "10") int size) {
        return roadmaps.history(user, employeeId, page, size);
    }

    @GetMapping("/employees/{employeeId}/roadmaps/latest")
    public RoadmapResponse latest(@AuthenticationPrincipal CurrentUser user, @PathVariable String employeeId) {
        return roadmaps.latest(user, employeeId);
    }

    @GetMapping("/roadmaps/{id}")
    public RoadmapResponse get(@AuthenticationPrincipal CurrentUser user, @PathVariable Long id) {
        return roadmaps.get(user, id);
    }

    @PostMapping("/roadmaps/{id}/guidance")
    public RoadmapResponse writeGuidance(@AuthenticationPrincipal CurrentUser user, @PathVariable Long id) {
        roadmaps.expectGuidance(user, id);
        guidance.request(id, user.employeeId());
        return roadmaps.get(user, id);
    }

    @GetMapping("/roadmaps")
    @PreAuthorize("hasRole('ADMIN')")
    public PageResponse<RoadmapSummary> byStatus(@RequestParam(defaultValue = "PROPOSED") ReviewStatus status,
                                                 @RequestParam(defaultValue = "0") int page,
                                                 @RequestParam(defaultValue = "20") int size) {
        return roadmaps.byStatus(status, page, size);
    }

    @PostMapping("/roadmaps/{id}/review")
    @PreAuthorize("hasRole('ADMIN')")
    public RoadmapResponse review(@AuthenticationPrincipal CurrentUser user, @PathVariable Long id,
                                  @Valid @RequestBody ReviewDecisionRequest request) {
        return roadmaps.review(user, id, request);
    }
}
