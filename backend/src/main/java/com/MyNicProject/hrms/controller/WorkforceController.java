package com.MyNicProject.hrms.controller;

import com.MyNicProject.hrms.dto.*;
import com.MyNicProject.hrms.security.CurrentUser;
import com.MyNicProject.hrms.service.SkillGapService;
import com.MyNicProject.hrms.service.WorkforceInsightService;
import com.MyNicProject.hrms.service.WorkforceMetricsService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/** Organisation figures and insights, for reporting officers only. */
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class WorkforceController {

    private final WorkforceMetricsService metrics;
    private final WorkforceInsightService insights;
    private final SkillGapService gaps;

    @GetMapping("/workforce/metrics")
    public WorkforceMetricsResponse metrics(@AuthenticationPrincipal CurrentUser user) {
        return metrics.metrics(user);
    }

    @GetMapping("/skills/{skillId}/gaps")
    public PageResponse<SkillCandidateResponse> candidates(@AuthenticationPrincipal CurrentUser user,
                                                           @PathVariable Long skillId,
                                                           @RequestParam(defaultValue = "false") boolean includeMet,
                                                           @RequestParam(defaultValue = "0") int page,
                                                           @RequestParam(defaultValue = "20") int size) {
        return gaps.candidates(user, skillId, includeMet, page, size);
    }

    @PostMapping("/workforce/insights")
    @ResponseStatus(HttpStatus.CREATED)
    public WorkforceInsightResponse generate(@AuthenticationPrincipal CurrentUser user,
                                             @RequestParam(defaultValue = "true") boolean interpret) {
        return insights.generate(user, interpret);
    }

    @GetMapping("/workforce/insights")
    public PageResponse<WorkforceInsightSummary> history(@AuthenticationPrincipal CurrentUser user,
                                                         @RequestParam(defaultValue = "0") int page,
                                                         @RequestParam(defaultValue = "10") int size) {
        return insights.history(user, page, size);
    }

    @GetMapping("/workforce/insights/{id}")
    public WorkforceInsightResponse get(@AuthenticationPrincipal CurrentUser user, @PathVariable Long id) {
        return insights.get(user, id);
    }

    @PostMapping("/workforce/insights/{id}/interpretation")
    public WorkforceInsightResponse interpret(@AuthenticationPrincipal CurrentUser user, @PathVariable Long id) {
        return insights.interpret(user, id);
    }
}
