package com.trusttrace.backend.util;

import com.trusttrace.backend.entity.RiskLevel;

public final class RiskLevelMapper {

    private RiskLevelMapper() {}

    public static RiskLevel fromPrediction(
            double eventModelScore,
            double accountRiskScore,
            double threshold,
            boolean thresholdCrossed
    ) {
        if (thresholdCrossed || accountRiskScore >= threshold) {
            return RiskLevel.HIGH;
        }
        double peak = Math.max(eventModelScore, accountRiskScore);
        if (peak >= Math.min(0.35, threshold * 0.58)) {
            return RiskLevel.MEDIUM;
        }
        return RiskLevel.LOW;
    }
}
