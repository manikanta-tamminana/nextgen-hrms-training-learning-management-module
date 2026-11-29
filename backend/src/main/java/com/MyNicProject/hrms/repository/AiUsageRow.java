package com.MyNicProject.hrms.repository;

import com.MyNicProject.hrms.entity.AiFeature;
import com.MyNicProject.hrms.entity.AiOutcome;

import java.math.BigDecimal;

/** @param pricedCalls how many of the calls have a cost estimate */
public record AiUsageRow(AiFeature feature, String provider, String model, AiOutcome outcome, long calls,
                         long inputTokens, long outputTokens, BigDecimal estimatedCostUsd, long pricedCalls) {
}
