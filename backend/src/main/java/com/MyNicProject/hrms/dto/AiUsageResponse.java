package com.MyNicProject.hrms.dto;

import com.MyNicProject.hrms.repository.AiUsageRow;

import java.math.BigDecimal;
import java.util.List;

/**
 * @param estimatedCostUsd  based on the configured prices; null when no call could be priced
 * @param dailyTokenBudget  null when no budget is set
 */
public record AiUsageResponse(int days, long calls, long inputTokens, long outputTokens,
                              BigDecimal estimatedCostUsd, long unpricedCalls, long tokensLast24Hours,
                              Long dailyTokenBudget, List<AiUsageRow> breakdown) {
}
