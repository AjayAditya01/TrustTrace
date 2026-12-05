package com.trusttrace.backend.ml;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

public record MlPredictRequest(
        @JsonProperty("account_id") String accountId,
        @JsonProperty("event_id") String eventId,
        @JsonProperty("timestamp") String timestamp,
        @JsonProperty("event_type") String eventType,
        @JsonProperty("is_new_device") int isNewDevice,
        @JsonProperty("is_new_country") int isNewCountry,
        @JsonProperty("failed_login_attempts") int failedLoginAttempts,
        @JsonProperty("ip_risk_score") double ipRiskScore,
        @JsonProperty("device_trust_score") double deviceTrustScore,
        @JsonProperty("geo_velocity_kmh") double geoVelocityKmh,
        @JsonProperty("mfa_success") int mfaSuccess,
        @JsonProperty("last_login_at") String lastLoginAt,
        @JsonProperty("history") List<MlHistoricalEvent> history,
        @JsonProperty("previous_event_scores") List<Double> previousEventScores,
        @JsonProperty("previous_event_model_version") String previousEventModelVersion,
        @JsonProperty("failed_mfa_attempts_24h") int failedMfaAttempts24h
) {
    public MlPredictRequest(
            String accountId,
            String eventId,
            String timestamp,
            String eventType,
            int isNewDevice,
            int isNewCountry,
            int failedLoginAttempts,
            double ipRiskScore,
            double deviceTrustScore,
            double geoVelocityKmh,
            int mfaSuccess,
            String lastLoginAt,
            List<MlHistoricalEvent> history,
            List<Double> previousEventScores,
            String previousEventModelVersion
    ) {
        this(
                accountId,
                eventId,
                timestamp,
                eventType,
                isNewDevice,
                isNewCountry,
                failedLoginAttempts,
                ipRiskScore,
                deviceTrustScore,
                geoVelocityKmh,
                mfaSuccess,
                lastLoginAt,
                history,
                previousEventScores,
                previousEventModelVersion,
                0
        );
    }

    public record MlHistoricalEvent(
            @JsonProperty("timestamp") String timestamp,
            @JsonProperty("event_type") String eventType,
            @JsonProperty("failed_login_attempts") int failedLoginAttempts
    ) {}
}
