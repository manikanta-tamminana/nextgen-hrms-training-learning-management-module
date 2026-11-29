package com.MyNicProject.hrms.dto;

import com.MyNicProject.hrms.entity.ReviewStatus;

import java.time.LocalDateTime;

public record RoadmapSummary(Long id, String employeeId, String employeeName, String department,
                             LocalDateTime createdAt, boolean current, ReviewStatus status, int steps,
                             Double startScore, Double projectedScore, long version) {
}
