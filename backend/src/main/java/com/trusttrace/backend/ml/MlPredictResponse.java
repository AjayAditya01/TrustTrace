package com.trusttrace.backend.ml;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.Map;

public record MlPredictResponse(
        @JsonProperty("account_id") String accountId,
        @JsonProperty("event_id") String eventId,
        @JsonProperty("model") String model,
        @JsonProperty("model_version") String modelVersion,
        @JsonProperty("prediction_type") String predictionType,
        @JsonProperty("event_model_score") Double eventModelScore,
        @JsonProperty("event_score_interpretation") String eventScoreInterpretation,
        @JsonProperty("account_risk_score") Double accountRiskScore,
        @JsonProperty("account_threshold") Double accountThreshold,
        @JsonProperty("account_threshold_crossed") Boolean accountThresholdCrossed,
        @JsonProperty("account_assessment_scope") String accountAssessmentScope,
        @JsonProperty("historical_features") Map<String, Integer> historicalFeatures,
        @JsonProperty("calculated_features") Map<String, Double> calculatedFeatures,
        @JsonProperty("observed_signals") Map<String, Object> observedSignals,
        @JsonProperty("message") String message
) {}
