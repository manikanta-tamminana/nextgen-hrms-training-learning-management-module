package com.MyNicProject.hrms.controller;

import com.MyNicProject.hrms.dto.*;
import com.MyNicProject.hrms.entity.ReviewStatus;
import com.MyNicProject.hrms.security.CurrentUser;
import com.MyNicProject.hrms.service.RecommendationExplanationService;
import com.MyNicProject.hrms.service.RecommendationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/** Not transactional: a run is saved first, and only then is model text requested for it. */
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class RecommendationController {

    private final RecommendationService recommendations;
    private final RecommendationExplanationService explanations;

    @PostMapping("/employees/{employeeId}/recommendation-runs")
    @ResponseStatus(HttpStatus.CREATED)
    public RecommendationRunResponse generate(@AuthenticationPrincipal CurrentUser user,
                                              @PathVariable String employeeId,
                                              @RequestParam(defaultValue = "true") boolean explain) {
        Long runId = recommendations.generate(user, employeeId, explain);
        explanations.request(runId, user.employeeId());
        return recommendations.get(user, runId);
    }

    @GetMapping("/employees/{employeeId}/recommendation-runs")
    public PageResponse<RecommendationRunSummary> history(@AuthenticationPrincipal CurrentUser user,
                                                          @PathVariable String employeeId,
                                                          @RequestParam(defaultValue = "0") int page,
                                                          @RequestParam(defaultValue = "10") int size) {
        return recommendations.history(user, employeeId, page, size);
    }

    @GetMapping("/employees/{employeeId}/recommendation-runs/latest")
    public RecommendationRunResponse latest(@AuthenticationPrincipal CurrentUser user,
                                            @PathVariable String employeeId) {
        return recommendations.latest(user, employeeId);
    }

    @GetMapping("/recommendation-runs/{runId}")
    public RecommendationRunResponse get(@AuthenticationPrincipal CurrentUser user, @PathVariable Long runId) {
        return recommendations.get(user, runId);
    }

    /** Asks for the model-written explanations again. */
    @PostMapping("/recommendation-runs/{runId}/explanations")
    public RecommendationRunResponse explain(@AuthenticationPrincipal CurrentUser user, @PathVariable Long runId) {
        recommendations.expectExplanations(user, runId);
        explanations.request(runId, user.employeeId());
        return recommendations.get(user, runId);
    }

    @GetMapping("/recommendations")
    @PreAuthorize("hasRole('ADMIN')")
    public PageResponse<PendingRecommendationResponse> byStatus(
            @RequestParam(defaultValue = "PROPOSED") ReviewStatus status,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return recommendations.byStatus(status, page, size);
    }

    @PostMapping("/recommendations/{id}/review")
    @PreAuthorize("hasRole('ADMIN')")
    public RecommendationRunResponse review(@AuthenticationPrincipal CurrentUser user, @PathVariable Long id,
                                            @Valid @RequestBody ReviewDecisionRequest request) {
        return recommendations.review(user, id, request);
    }
}
