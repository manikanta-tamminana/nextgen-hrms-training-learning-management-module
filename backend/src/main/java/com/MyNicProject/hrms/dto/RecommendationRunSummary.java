package com.MyNicProject.hrms.dto;

import com.MyNicProject.hrms.entity.AiStatus;

import java.time.LocalDateTime;

public record RecommendationRunSummary(Long id, LocalDateTime createdAt, String generatedByName, boolean current,
                                       Double gapScore, int recommendations, int approved, int rejected,
                                       AiStatus aiStatus) {
}
