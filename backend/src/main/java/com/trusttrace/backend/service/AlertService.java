package com.trusttrace.backend.service;

import com.trusttrace.backend.dto.SecurityDtos.IdentityEventDto;
import com.trusttrace.backend.dto.SecurityDtos.IncidentCompatDto;
import com.trusttrace.backend.dto.SecurityDtos.SecurityAlertDto;
import com.trusttrace.backend.dto.SecurityDtos.UpdateAlertRequest;
import com.trusttrace.backend.entity.AlertStatus;
import com.trusttrace.backend.entity.IdentityEvent;
import com.trusttrace.backend.entity.RiskLevel;
import com.trusttrace.backend.entity.RiskPrediction;
import com.trusttrace.backend.entity.SecurityAlert;
import com.trusttrace.backend.exception.ApiException;
import com.trusttrace.backend.repository.IdentityEventRepository;
import com.trusttrace.backend.repository.RiskPredictionRepository;
import com.trusttrace.backend.repository.SecurityAlertRepository;
import com.trusttrace.backend.security.TrustTracePrincipal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AlertService {

    private static final List<AlertStatus> RESOLVED_STATUSES =
            List.of(AlertStatus.RESOLVED, AlertStatus.FALSE_POSITIVE);

    private final SecurityAlertRepository alertRepository;
    private final IdentityEventRepository eventRepository;
    private final RiskPredictionRepository predictionRepository;
    private final DtoMapperService mapper;

    public AlertService(
            SecurityAlertRepository alertRepository,
            IdentityEventRepository eventRepository,
            RiskPredictionRepository predictionRepository,
            DtoMapperService mapper
    ) {
        this.alertRepository = alertRepository;
        this.eventRepository = eventRepository;
        this.predictionRepository = predictionRepository;
        this.mapper = mapper;
    }

    @Transactional
    public void createAlertIfWarranted(IdentityEvent event, RiskPrediction prediction) {
        if (event == null || prediction == null) {
            return;
        }
        if (!prediction.isAccountThresholdCrossed() && prediction.getRiskLevel() != RiskLevel.HIGH) {
            return;
        }
        if (event.getId() != null && alertRepository.findByEvent_Id(event.getId()).isPresent()) {
            return;
        }

        Optional<SecurityAlert> activeAlertOpt = findActiveAlertForEvent(event);
        if (activeAlertOpt.isPresent()) {
            correlateIntoExistingAlert(activeAlertOpt.get(), event, prediction);
            return;
        }

        SecurityAlert alert = new SecurityAlert();
        alert.setUserAccount(event.getUserAccount());
        alert.setAccountId(event.getAccountId());
        alert.setEvent(event);
        alert.setPrediction(prediction);
        alert.setRiskLevel(prediction.getRiskLevel());
        alert.setStatus(AlertStatus.NEW);
        alert.setSimulated(event.isSimulated());
        alert.setRiskScore(prediction.getAccountRiskScore());
        alert.setAssociatedEventsJson(mapper.toJson(List.of(event.getEventId())));
        alert.setTitle("Risk threshold crossed on " + event.getEventType().replace('_', ' '));
        alert.setDescription(buildAlertDescription(event, prediction, 1, prediction.getAccountRiskScore()));
        alertRepository.save(alert);
    }

    private Optional<SecurityAlert> findActiveAlertForEvent(IdentityEvent event) {
        if (!event.isSimulated()) {
            return alertRepository.findFirstByAccountIdAndSimulatedFalseAndStatusNotInOrderByCreatedAtDesc(
                    event.getAccountId(),
                    RESOLVED_STATUSES
            );
        }
        if (event.getUserAccount() != null && event.getUserAccount().getId() != null) {
            return alertRepository.findFirstByAccountIdAndSimulatedTrueAndUserAccount_IdAndStatusNotInOrderByCreatedAtDesc(
                    event.getAccountId(),
                    event.getUserAccount().getId(),
                    RESOLVED_STATUSES
            );
        }
        return alertRepository.findFirstByAccountIdAndSimulatedTrueAndStatusNotInOrderByCreatedAtDesc(
                event.getAccountId(),
                RESOLVED_STATUSES
        );
    }

    private void correlateIntoExistingAlert(
            SecurityAlert existing,
            IdentityEvent newEvent,
            RiskPrediction newPrediction
    ) {
        List<String> associatedIds = mapper.resolveAssociatedEventIds(existing);
        if (associatedIds.contains(newEvent.getEventId())) {
            return;
        }
        associatedIds.add(newEvent.getEventId());
        existing.setAssociatedEventsJson(mapper.toJson(associatedIds));

        double existingScore = existing.getRiskScore() != null
                ? existing.getRiskScore()
                : (existing.getPrediction() != null ? existing.getPrediction().getAccountRiskScore() : 0.0);
        double peakScore = Math.max(existingScore, newPrediction.getAccountRiskScore());
        existing.setRiskScore(peakScore);
        if (newPrediction.getAccountRiskScore() > existingScore) {
            existing.setPrediction(newPrediction);
        }
        if (riskSeverityRank(newPrediction.getRiskLevel()) > riskSeverityRank(existing.getRiskLevel())) {
            existing.setRiskLevel(newPrediction.getRiskLevel());
        }
        existing.setDescription(buildAlertDescription(newEvent, newPrediction, associatedIds.size(), peakScore));
        existing.setUpdatedAt(Instant.now());
        alertRepository.saveAndFlush(existing);
    }

    private String buildAlertDescription(
            IdentityEvent latestEvent,
            RiskPrediction prediction,
            int correlatedCount,
            double peakScore
    ) {
        String raw = correlatedCount <= 1
                ? String.format(
                        "Account %s recorded an account risk score of %.3f (threshold %.3f) on event %s. %s",
                        latestEvent.getAccountId(),
                        peakScore,
                        prediction.getAccountThreshold(),
                        latestEvent.getEventId(),
                        prediction.getMessage()
                )
                : String.format(
                        "Account %s escalated across %d correlated events (latest %s, peak risk score %.3f, threshold %.3f). %s",
                        latestEvent.getAccountId(),
                        correlatedCount,
                        latestEvent.getEventId(),
                        peakScore,
                        prediction.getAccountThreshold(),
                        prediction.getMessage()
                );
        return raw.length() <= 1000 ? raw : raw.substring(0, 1000);
    }

    private int riskSeverityRank(RiskLevel level) {
        if (level == null) return 0;
        return switch (level) {
            case LOW -> 1;
            case MEDIUM -> 2;
            case HIGH -> 3;
        };
    }

    @Transactional(readOnly = true)
    public List<SecurityAlertDto> listAlerts(
            TrustTracePrincipal principal,
            RiskLevel riskLevel,
            AlertStatus status,
            String search
    ) {
        return listAlerts(principal, riskLevel, status, search, null);
    }

    @Transactional(readOnly = true)
    public List<SecurityAlertDto> listAlerts(
            TrustTracePrincipal principal,
            RiskLevel riskLevel,
            AlertStatus status,
            String search,
            Boolean simulated
    ) {
        List<SecurityAlert> base;
        if (Boolean.TRUE.equals(simulated)) {
            base = fetchOwnerSimulatedAlerts(principal);
        } else if (Boolean.FALSE.equals(simulated) || principal.isAdmin()) {
            base = fetchGenuineAuthorizedAlerts(principal);
        } else {
            base = fetchUserAlertsIncludingOwnSimulated(principal);
        }

        return base.stream()
                .filter(a -> riskLevel == null || a.getRiskLevel() == riskLevel)
                .filter(a -> status == null || a.getStatus() == status)
                .filter(a -> matchesSearch(a, search))
                .map(mapper::toAlertDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<SecurityAlertDto> listSimulatedAlerts(TrustTracePrincipal principal) {
        return fetchOwnerSimulatedAlerts(principal).stream()
                .map(mapper::toAlertDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public SecurityAlertDto getAlert(String alertId, TrustTracePrincipal principal) {
        SecurityAlert alert = findAuthorizedAlert(alertId, principal);
        return mapper.toAlertDto(alert);
    }

    @Transactional
    public SecurityAlertDto acknowledgeAlert(String alertId, TrustTracePrincipal principal) {
        SecurityAlert alert = findAuthorizedAlert(alertId, principal);
        if (alert.isSimulated()) {
            if (alert.getStatus() == AlertStatus.NEW || alert.getStatus() == AlertStatus.INVESTIGATING) {
                alert.setStatus(AlertStatus.RESOLVED);
            }
        } else if (alert.getStatus() == AlertStatus.NEW) {
            alert.setStatus(AlertStatus.INVESTIGATING);
        }
        if (principal.isAdmin() && alert.getAssignedAdminEmail() == null) {
            alert.setAssignedAdminEmail(principal.email());
        }
        return mapper.toAlertDto(alertRepository.saveAndFlush(alert));
    }

    @Transactional
    public SecurityAlertDto updateAlert(
            String alertId,
            UpdateAlertRequest request,
            TrustTracePrincipal principal
    ) {
        if (!principal.isAdmin()) {
            throw new ApiException(
                    HttpStatus.FORBIDDEN,
                    "ADMIN_REQUIRED",
                    "Only administrators can update alert triage status and notes."
            );
        }
        SecurityAlert alert = alertRepository.findByAlertId(alertId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "ALERT_NOT_FOUND", "Alert not found."));
        if (alert.isSimulated() && !isAuthorizedForAlert(alert, principal)) {
            throw new ApiException(
                    HttpStatus.FORBIDDEN,
                    "FORBIDDEN",
                    "You cannot access simulated alerts for another user."
            );
        }

        if (request.status() != null) {
            alert.setStatus(request.status());
        }
        if (request.investigationNotes() != null) {
            alert.setInvestigationNotes(request.investigationNotes().trim());
        }
        if (request.assignedAdminEmail() != null && !request.assignedAdminEmail().isBlank()) {
            alert.setAssignedAdminEmail(request.assignedAdminEmail().trim());
        } else if (alert.getAssignedAdminEmail() == null) {
            alert.setAssignedAdminEmail(principal.email());
        }
        return mapper.toAlertDto(alertRepository.save(alert));
    }

    @Transactional(readOnly = true)
    public List<IncidentCompatDto> listIncidents(
            TrustTracePrincipal principal,
            String statusFilter,
            String severityFilter,
            String search
    ) {
        AlertStatus status = parseCompatStatus(statusFilter);
        RiskLevel risk = parseRiskLevel(severityFilter);
        List<SecurityAlert> alerts = fetchGenuineAuthorizedAlerts(principal);

        return alerts.stream()
                .filter(a -> risk == null || a.getRiskLevel() == risk)
                .filter(a -> status == null || a.getStatus() == status)
                .filter(a -> matchesSearch(a, search))
                .map(a -> mapper.toIncidentCompatDto(a, null))
                .toList();
    }

    @Transactional(readOnly = true)
    public IncidentCompatDto getIncidentDetail(String alertId, TrustTracePrincipal principal) {
        SecurityAlert alert = findGenuineAuthorizedIncident(alertId, principal);
        List<String> associatedIds = mapper.resolveAssociatedEventIds(alert);
        List<IdentityEvent> correlated = associatedIds.stream()
                .map(eventRepository::findByEventId)
                .flatMap(Optional::stream)
                .filter(e -> !e.isSimulated())
                .sorted((a, b) -> b.getEventTimestamp().compareTo(a.getEventTimestamp()))
                .toList();
        if (correlated.isEmpty() && alert.getEvent() != null && !alert.getEvent().isSimulated()) {
            correlated = List.of(alert.getEvent());
        }

        List<IdentityEventDto> dtos = correlated.stream()
                .map(e -> mapper.toEventDto(
                        e,
                        predictionRepository.findByEventId(e.getEventId()).orElse(null)
                ))
                .toList();
        return mapper.toIncidentCompatDto(alert, dtos);
    }

    @Transactional
    public IncidentCompatDto updateIncidentStatus(
            String alertId,
            String compatStatus,
            String notes,
            TrustTracePrincipal principal
    ) {
        AlertStatus mappedStatus = parseCompatStatus(compatStatus);
        if (mappedStatus == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_STATUS", "Unsupported alert/incident status.");
        }
        findGenuineAuthorizedIncident(alertId, principal);
        UpdateAlertRequest req = new UpdateAlertRequest(mappedStatus, notes, principal.email());
        SecurityAlertDto updated = updateAlert(alertId, req, principal);
        return getIncidentDetail(updated.alertId(), principal);
    }

    private List<SecurityAlert> fetchGenuineAuthorizedAlerts(TrustTracePrincipal principal) {
        if (principal.isAdmin()) {
            return alertRepository.findBySimulatedFalseOrderByCreatedAtDesc();
        }
        return alertRepository.findByAccountIdAndSimulatedFalseOrderByCreatedAtDesc(principal.publicId());
    }

    private List<SecurityAlert> fetchOwnerSimulatedAlerts(TrustTracePrincipal principal) {
        return alertRepository
                .findBySimulatedTrueAndUserAccount_IdOrderByCreatedAtDesc(principal.id())
                .stream()
                .filter(a -> isAuthorizedForAlert(a, principal))
                .toList();
    }

    private List<SecurityAlert> fetchUserAlertsIncludingOwnSimulated(TrustTracePrincipal principal) {
        return alertRepository
                .findByAccountIdOrUserAccount_IdOrderByCreatedAtDesc(principal.publicId(), principal.id())
                .stream()
                .filter(a -> isAuthorizedForAlert(a, principal))
                .toList();
    }

    private boolean isAuthorizedForAlert(SecurityAlert alert, TrustTracePrincipal principal) {
        if (alert.isSimulated()) {
            if (alert.getUserAccount() != null) {
                return principal.id().equals(alert.getUserAccount().getId());
            }
            return principal.publicId().equals(alert.getAccountId());
        }
        return principal.isAdmin() || principal.publicId().equals(alert.getAccountId());
    }

    private SecurityAlert findGenuineAuthorizedIncident(String alertId, TrustTracePrincipal principal) {
        SecurityAlert alert = alertRepository.findByAlertId(alertId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "INCIDENT_NOT_FOUND", "Incident not found."));
        if (alert.isSimulated()) {
            throw new ApiException(HttpStatus.NOT_FOUND, "INCIDENT_NOT_FOUND", "Incident not found.");
        }
        if (!isAuthorizedForAlert(alert, principal)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "You cannot access incidents for another account.");
        }
        return alert;
    }

    private SecurityAlert findAuthorizedAlert(String alertId, TrustTracePrincipal principal) {
        SecurityAlert alert = alertRepository.findByAlertId(alertId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "ALERT_NOT_FOUND", "Alert not found."));
        if (!isAuthorizedForAlert(alert, principal)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "You cannot access alerts for another account.");
        }
        return alert;
    }

    private boolean matchesSearch(SecurityAlert a, String search) {
        if (search == null || search.isBlank()) return true;
        String q = search.trim().toLowerCase();
        return a.getAlertId().toLowerCase().contains(q)
                || a.getAccountId().toLowerCase().contains(q)
                || a.getTitle().toLowerCase().contains(q)
                || a.getDescription().toLowerCase().contains(q);
    }

    private AlertStatus parseCompatStatus(String value) {
        if (value == null || value.isBlank() || "ALL".equalsIgnoreCase(value)) return null;
        String upper = value.trim().toUpperCase();
        if ("OPEN".equals(upper) || "NEW".equals(upper)) return AlertStatus.NEW;
        if ("INVESTIGATING".equals(upper) || "ESCALATED".equals(upper)) return AlertStatus.INVESTIGATING;
        if ("RESOLVED".equals(upper)) return AlertStatus.RESOLVED;
        if ("FALSE_POSITIVE".equals(upper)) return AlertStatus.FALSE_POSITIVE;
        return null;
    }

    private RiskLevel parseRiskLevel(String value) {
        if (value == null || value.isBlank() || "ALL".equalsIgnoreCase(value)) return null;
        String upper = value.trim().toUpperCase();
        if ("CRITICAL".equals(upper) || "HIGH".equals(upper)) return RiskLevel.HIGH;
        if ("MEDIUM".equals(upper)) return RiskLevel.MEDIUM;
        if ("LOW".equals(upper)) return RiskLevel.LOW;
        return null;
    }
}
