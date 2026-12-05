package com.trusttrace.backend.dto;

import com.trusttrace.backend.entity.AlertStatus;
import com.trusttrace.backend.entity.RiskLevel;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.time.Instant;
import java.util.List;
import java.util.Map;

public final class SecurityDtos {

    public record IngestEventRequest(
            String accountId,
            String eventId,
            Instant timestamp,
            @NotBlank
            @Pattern(
                    regexp = "login|password_reset|recovery_change|profile_change",
                    message = "eventType must be one of: login, password_reset, recovery_change, profile_change"
            )
            String eventType,
            Boolean loginSuccessful,
            String ipAddress,
            String country,
            String location,
            String deviceId,
            String deviceName,
            String browser,
            String operatingSystem,
            boolean isNewDevice,
            boolean isNewCountry,
            @Min(0) int failedLoginAttempts,
            @DecimalMin("0.0") @DecimalMax("1.0") double ipRiskScore,
            @DecimalMin("0.0") @DecimalMax("1.0") double deviceTrustScore,
            @DecimalMin("0.0") double geoVelocityKmh,
            boolean mfaSuccess,
            String metadataJson
    ) {}

    public record IdentityEventDto(
            String eventId,
            String accountId,
            String accountLabel,
            String eventType,
            Boolean loginSuccessful,
            String deviceId,
            String deviceName,
            String browser,
            String operatingSystem,
            String timestamp,
            String location,
            String country,
            String ipAddress,
            RiskLevel riskStatus,
            Double eventModelScore,
            Double accountRiskScore,
            Boolean mfaSuccess,
            Boolean isNewDevice,
            Boolean isNewCountry,
            Integer failedLoginAttempts,
            Double ipRiskScore,
            Double deviceTrustScore,
            Double geoVelocityKmh,
            boolean simulated,
            String scenarioKey,
            String predictionStatus,
            String predictionError
    ) {}

    public record EventIngestResponse(
            IdentityEventDto event,
            ThreatAssessmentDto assessment
    ) {}

    public record ThreatAssessmentDto(
            String predictionId,
            String accountId,
            String eventId,
            String model,
            String modelVersion,
            String predictionType,
            String predictionTimestamp,
            double eventModelScore,
            String eventScoreInterpretation,
            double accountRiskScore,
            double accountThreshold,
            boolean accountThresholdCrossed,
            RiskLevel riskLevel,
            String accountAssessmentScope,
            Map<String, Integer> historicalFeatures,
            Map<String, Double> calculatedFeatures,
            Map<String, Object> observedSignals,
            String message,
            boolean simulated
    ) {}

    public record PaginatedResponse<T>(
            List<T> items,
            long total,
            int page,
            int pageSize,
            int totalPages
    ) {}

    public record SecurityAlertDto(
            String alertId,
            String title,
            String description,
            RiskLevel severity,
            AlertStatus status,
            String accountId,
            String eventId,
            String investigationNotes,
            String assignedAdminEmail,
            String createdAt,
            String updatedAt,
            boolean acknowledged,
            boolean simulated,
            Double riskScore,
            List<String> associatedEvents
    ) {
        public SecurityAlertDto(
                String alertId,
                String title,
                String description,
                RiskLevel severity,
                AlertStatus status,
                String accountId,
                String eventId,
                String investigationNotes,
                String assignedAdminEmail,
                String createdAt,
                String updatedAt,
                boolean acknowledged,
                boolean simulated
        ) {
            this(
                    alertId,
                    title,
                    description,
                    severity,
                    status,
                    accountId,
                    eventId,
                    investigationNotes,
                    assignedAdminEmail,
                    createdAt,
                    updatedAt,
                    acknowledged,
                    simulated,
                    null,
                    eventId != null ? List.of(eventId) : List.of()
            );
        }
    }

    public record UpdateAlertRequest(
            AlertStatus status,
            String investigationNotes,
            String assignedAdminEmail
    ) {}

    public record IncidentCompatDto(
            String incidentId,
            String severity,
            String accountId,
            String accountEmail,
            int eventCount,
            String status,
            String createdAt,
            String updatedAt,
            String summary,
            Double maxAccountRiskScore,
            List<IdentityEventDto> correlatedEvents,
            String notes,
            boolean simulated
    ) {}

    public record UpdateIncidentStatusRequest(
            @NotNull String status,
            String notes
    ) {}

    public record ActivitySeriesPoint(
            String label,
            long totalEvents,
            long suspiciousEvents,
            long failedLogins
    ) {}

    public record DashboardSummaryDto(
            String accountSecuritySummary,
            String lastUpdatedAt,
            long totalRegisteredUsers,
            long totalSecurityEvents,
            long suspiciousEvents,
            long activeAlerts,
            RiskLevel accountRiskStatus,
            Double averageAccountRiskScore,
            Map<String, Long> riskDistribution,
            List<ActivitySeriesPoint> activitySeries,
            List<IdentityEventDto> recentEvents,
            List<SecurityAlertDto> recentAlerts
    ) {}

    public record ActivityAnalyticsDto(
            String range,
            List<LoginActivityPoint> loginActivity,
            List<EventDistributionPoint> eventDistribution,
            List<DeviceActivityPoint> deviceActivity,
            List<IdentityEventDto> timeline
    ) {
        public record LoginActivityPoint(String period, long successfulLogins, long failedLogins) {}
        public record EventDistributionPoint(String eventType, long count) {}
        public record DeviceActivityPoint(
                String deviceName,
                String platform,
                long eventCount,
                long suspiciousCount,
                double trustScore
        ) {}
    }

    public record SimulationRequestDto(
            @NotBlank String scenarioKey,
            @NotBlank String accountId,
            String eventId,
            @NotBlank String timestamp,
            @NotBlank
            @Pattern(regexp = "login|password_reset|recovery_change|profile_change")
            String eventType,
            boolean isNewDevice,
            boolean isNewCountry,
            @Min(0) int failedLoginAttempts,
            @DecimalMin("0.0") @DecimalMax("1.0") double ipRiskScore,
            @DecimalMin("0.0") @DecimalMax("1.0") double deviceTrustScore,
            @DecimalMin("0.0") double geoVelocityKmh,
            boolean mfaSuccess,
            String lastLoginAt,
            List<SimulationHistoryEventInput> history,
            List<Double> previousEventScores,
            String previousEventModelVersion
    ) {}

    public record SimulationHistoryEventInput(
            @NotBlank String timestamp,
            @NotBlank
            @Pattern(regexp = "login|password_reset|recovery_change|profile_change")
            String event_type,
            @Min(0) int failed_login_attempts
    ) {}

    public record SimulationHistoryItemDto(
            String simulationId,
            String scenarioKey,
            String executedAt,
            SimulationRequestDto request,
            ThreatAssessmentDto assessment
    ) {}

    public record TrustedDeviceDto(
            String deviceId,
            String accountId,
            String deviceName,
            String platform,
            String browser,
            String location,
            double trustScore,
            boolean trusted,
            boolean currentSession,
            String lastSeenAt,
            String firstSeenAt
    ) {}

    public record UpdateDeviceTrustRequest(boolean trusted) {}

    public record SecuritySettingsDto(
            boolean emailAlertsEnabled,
            boolean highRiskImmediateAlert,
            String digestFrequency,
            Double configuredRiskThreshold,
            String modelVersion,
            int sessionTimeoutMinutes
    ) {}

    public record UpdateSecuritySettingsRequest(
            Boolean emailAlertsEnabled,
            Boolean highRiskImmediateAlert,
            String digestFrequency,
            Integer sessionTimeoutMinutes
    ) {}

    public record BackendHealthDto(
            boolean javaBackendReachable,
            boolean mlEngineHealthy,
            String identityModelVersion,
            String checkedAt,
            String message
    ) {}
}
