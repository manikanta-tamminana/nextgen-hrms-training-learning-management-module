package com.MyNicProject.hrms.dto;

import com.MyNicProject.hrms.entity.ReviewStatus;
import com.MyNicProject.hrms.learning.CourseState;

import java.time.LocalDateTime;
import java.util.List;

/**
 * @param startScore     gap score when the plan was made
 * @param projectedScore gap score if every course in the plan ends in an approved certificate
 * @param currentScore   gap score today
 * @param completedSteps steps with a valid approved certificate today
 */
public record RoadmapResponse(
        Long id, String employeeId, String employeeName, String jobRole, LocalDateTime createdAt,
        String generatedById, String generatedByName, boolean current, String formulaVersion,
        Double startScore, Double projectedScore, Double currentScore, int completedSteps, String overview,
        NarrativeResponse ai, ReviewStatus status, String reviewedByName, LocalDateTime reviewedAt,
        String reviewNote, long version, List<Target> targets, List<Step> steps) {

    public record Target(Long skillId, String skill, int startLevel, int currentLevel, int requiredLevel,
                         int projectedLevel, int importance) {
    }

    /**
     * @param progress  where the person stands with this course today
     * @param milestone written by fixed rules, as is {@code outcome}
     * @param guidance  written by a model (see {@code ai.source}), or null
     */
    public record Step(int step, Long moduleId, String module, List<String> requiresFirst,
                       boolean prerequisiteOnly, List<RecommendationRunResponse.Closes> skills, Double scoreAfter,
                       String milestone, String outcome, String guidance, CourseState progress) {
    }
}
