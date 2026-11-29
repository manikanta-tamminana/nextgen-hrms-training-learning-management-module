package com.MyNicProject.hrms.dto;

import com.MyNicProject.hrms.entity.AiStatus;

import java.time.LocalDateTime;

public record WorkforceInsightSummary(Long id, LocalDateTime createdAt, String generatedByName, AiStatus aiStatus) {
}
