package com.trusttrace.backend.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.trusttrace.backend.dto.AuthDtos.UserProfileDto;
import com.trusttrace.backend.dto.SecurityDtos.IdentityEventDto;
import com.trusttrace.backend.dto.SecurityDtos.IncidentCompatDto;
import com.trusttrace.backend.dto.SecurityDtos.SecurityAlertDto;
import com.trusttrace.backend.dto.SecurityDtos.ThreatAssessmentDto;
import com.trusttrace.backend.dto.SecurityDtos.TrustedDeviceDto;
import com.trusttrace.backend.entity.AlertStatus;
import com.trusttrace.backend.entity.IdentityEvent;
import com.trusttrace.backend.entity.RiskLevel;
import com.trusttrace.backend.entity.RiskPrediction;
import com.trusttrace.backend.entity.SecurityAlert;
import com.trusttrace.backend.entity.TrackedDevice;
import com.trusttrace.backend.entity.UserAccount;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Service;

@Service
public class DtoMapperService {

    private final ObjectMapper objectMapper;

    public DtoMapperService(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public UserProfileDto toUserDto(UserAccount user) {
        return new UserProfileDto(
                user.getPublicId(),
                user.getEmail(),
                user.getFullName(),
                user.getRole().name(),
                user.getOrganization(),
                user.getStatus().name(),
                user.getLastSuccessfulLoginAt() != null ? user.getLastSuccessfulLoginAt().toString() : null,
                user.getCreatedAt() != null ? user.getCreatedAt().toString() : null
        );
    }

    public IdentityEventDto toEventDto(IdentityEvent event, RiskPrediction prediction) {
        RiskLevel riskStatus = prediction != null ? prediction.getRiskLevel() : RiskLevel.LOW;
        Double eventScore = prediction != null ? prediction.getEventModelScore() : null;
        Double accountScore = prediction != null ? prediction.getAccountRiskScore() : null;
        String accountLabel = event.getUserAccount() != null ? event.getUserAccount().getFullName() : null;

        return new IdentityEventDto(
                event.getEventId(),
                event.getAccountId(),
                accountLabel,
                event.getEventType(),
                event.getLoginSuccessful(),
                event.getDeviceId(),
                event.getDeviceName(),
                event.getBrowser(),
                event.getOperatingSystem(),
                event.getEventTimestamp().toString(),
                event.getLocation(),
                event.getCountry(),
                event.getIpAddress(),
                prediction != null ? riskStatus : null,
                eventScore,
                accountScore,
                event.isMfaSuccess(),
                event.isNewDevice(),
                event.isNewCountry(),
                event.getFailedLoginAttempts(),
                event.getIpRiskScore(),
                event.getDeviceTrustScore(),
                event.getGeoVelocityKmh(),
                event.isSimulated(),
                event.getScenarioKey(),
                event.getPredictionStatus().name(),
                event.getPredictionError()
        );
    }

    public ThreatAssessmentDto toThreatAssessmentDto(RiskPrediction p) {
        return new ThreatAssessmentDto(
                p.getPredictionId(),
                p.getAccountId(),
                p.getEventId(),
                p.getModelName(),
                p.getModelVersion(),
                p.getPredictionType(),
                p.getPredictionTimestamp().toString(),
                p.getEventModelScore(),
                p.getEventScoreInterpretation(),
                p.getAccountRiskScore(),
                p.getAccountThreshold(),
                p.isAccountThresholdCrossed(),
                p.getRiskLevel(),
                p.getAccountAssessmentScope(),
                fromJsonMapInt(p.getHistoricalFeaturesJson()),
                fromJsonMapDouble(p.getCalculatedFeaturesJson()),
                fromJsonMapObject(p.getObservedSignalsJson()),
                p.getMessage(),
                p.isSimulated()
        );
    }

    public SecurityAlertDto toAlertDto(SecurityAlert alert) {
        return new SecurityAlertDto(
                alert.getAlertId(),
                alert.getTitle(),
                alert.getDescription(),
                alert.getRiskLevel(),
                alert.getStatus(),
                alert.getAccountId(),
                alert.getEvent() != null ? alert.getEvent().getEventId() : null,
                alert.getInvestigationNotes(),
                alert.getAssignedAdminEmail(),
                alert.getCreatedAt().toString(),
                alert.getUpdatedAt().toString(),
                alert.getStatus() != AlertStatus.NEW,
                alert.isSimulated(),
                resolveAlertRiskScore(alert),
                resolveAssociatedEventIds(alert)
        );
    }

    public IncidentCompatDto toIncidentCompatDto(
            SecurityAlert alert,
            List<IdentityEventDto> correlatedEvents
    ) {
        String compatStatus = alert.getStatus() == AlertStatus.NEW ? "OPEN" : alert.getStatus().name();
        Double maxScore = resolveAlertRiskScore(alert);
        String email = alert.getUserAccount() != null ? alert.getUserAccount().getEmail() : null;
        List<String> associatedIds = resolveAssociatedEventIds(alert);
        int eventCount = correlatedEvents != null
                ? correlatedEvents.size()
                : Math.max(associatedIds.size(), alert.getEvent() != null ? 1 : 0);

        return new IncidentCompatDto(
                alert.getAlertId(),
                alert.getRiskLevel().name(),
                alert.getAccountId(),
                email,
                eventCount,
                compatStatus,
                alert.getCreatedAt().toString(),
                alert.getUpdatedAt().toString(),
                alert.getDescription(),
                maxScore,
                correlatedEvents,
                alert.getInvestigationNotes(),
                alert.isSimulated()
        );
    }

    public List<String> resolveAssociatedEventIds(SecurityAlert alert) {
        Set<String> ids = new LinkedHashSet<>();
        List<String> parsed = fromJson(alert.getAssociatedEventsJson(), new TypeReference<>() {}, List.of());
        if (parsed != null) {
            for (String item : parsed) {
                if (item != null && !item.isBlank()) {
                    ids.add(item.trim());
                }
            }
        }
        if (alert.getEvent() != null && alert.getEvent().getEventId() != null) {
            ids.add(alert.getEvent().getEventId());
        }
        return new ArrayList<>(ids);
    }

    private Double resolveAlertRiskScore(SecurityAlert alert) {
        if (alert.getRiskScore() != null) {
            return alert.getRiskScore();
        }
        return alert.getPrediction() != null ? alert.getPrediction().getAccountRiskScore() : null;
    }

    public TrustedDeviceDto toDeviceDto(TrackedDevice device, String currentDeviceId) {
        return new TrustedDeviceDto(
                device.getDeviceId(),
                device.getAccountId(),
                device.getDeviceName(),
                device.getOperatingSystem() != null ? device.getOperatingSystem() : "Unknown OS",
                device.getBrowser(),
                device.getLocation(),
                device.getTrustScore(),
                device.isTrusted(),
                currentDeviceId != null && currentDeviceId.equals(device.getDeviceId()),
                device.getLastSeenAt().toString(),
                device.getFirstSeenAt().toString()
        );
    }

    public String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException ex) {
            return "{}";
        }
    }

    public <T> T fromJson(String json, TypeReference<T> ref, T fallback) {
        if (json == null || json.isBlank()) {
            return fallback;
        }
        try {
            return objectMapper.readValue(json, ref);
        } catch (JsonProcessingException ex) {
            return fallback;
        }
    }

    private Map<String, Integer> fromJsonMapInt(String json) {
        return fromJson(json, new TypeReference<>() {}, Collections.emptyMap());
    }

    private Map<String, Double> fromJsonMapDouble(String json) {
        return fromJson(json, new TypeReference<>() {}, Collections.emptyMap());
    }

    private Map<String, Object> fromJsonMapObject(String json) {
        return fromJson(json, new TypeReference<>() {}, Collections.emptyMap());
    }
}
