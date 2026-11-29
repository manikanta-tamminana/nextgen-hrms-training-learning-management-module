package com.MyNicProject.hrms.dto;

import com.MyNicProject.hrms.entity.ReviewStatus;
import com.MyNicProject.hrms.entity.SkillEvidence;
import com.MyNicProject.hrms.learning.Readiness;

import java.time.LocalDateTime;
import java.util.List;

/**
 * @param current  false once a newer run replaced this one
 * @param outdated true when the person's skills or requirements changed since this current run
 * @param summary  written by fixed rules; model text is in {@code ai}
 */
public record RecommendationRunResponse(
        Long id, String employeeId, String employeeName, String jobRole, LocalDateTime createdAt,
        String generatedById, String generatedByName, boolean current, boolean outdated,
        String formulaVersion, Double gapScore, Double coverage, int gapPoints, int maximumPoints,
        String summary, NarrativeResponse ai, List<Gap> gaps, List<Item> recommendations) {

    /** @param bestCourseLevel null when no offered course teaches the skill */
    public record Gap(Long skillId, String skill, int requiredLevel, int currentLevel, int importance,
                      SkillEvidence evidence, Integer bestCourseLevel) {
    }

    /**
     * @param score         share of all gap points this course would close, 0 to 100
     * @param explanation   written by fixed rules
     * @param aiExplanation written by a model (see {@code ai.source}), or null
     */
    public record Item(Long id, int rank, Long moduleId, String module, double score, int pointsClosed,
                       Readiness readiness, boolean assigned, List<String> requiresFirst, String explanation,
                       String aiExplanation, ReviewStatus status, String reviewedByName, LocalDateTime reviewedAt,
                       String reviewNote, long version, List<Closes> skills) {
    }

    public record Closes(Long skillId, String skill, int fromLevel, int toLevel, int importance, int points) {
    }
}
