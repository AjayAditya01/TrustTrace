package com.trusttrace.backend.ml;

import com.fasterxml.jackson.annotation.JsonProperty;

public record HistoricalFeatureSummary(
        @JsonProperty("failed_attempts_24h") int failedAttempts24h,
        @JsonProperty("failed_attempts_72h") int failedAttempts72h,
        @JsonProperty("failed_mfa_attempts_24h") int failedMfaAttempts24h
) {}
