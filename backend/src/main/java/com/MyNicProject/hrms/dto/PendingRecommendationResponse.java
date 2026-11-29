package com.MyNicProject.hrms.dto;

import com.MyNicProject.hrms.entity.ReviewStatus;
import com.MyNicProject.hrms.learning.Readiness;

import java.time.LocalDateTime;

/** One line of the officers' review list. */
public record PendingRecommendationResponse(Long id, Long runId, String employeeId, String employeeName,
                                            String department, Long moduleId, String module, int rank,
                                            double score, Readiness readiness, ReviewStatus status,
                                            String explanation, LocalDateTime createdAt, long version) {
}
