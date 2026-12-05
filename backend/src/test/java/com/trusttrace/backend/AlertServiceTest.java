package com.trusttrace.backend;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.trusttrace.backend.dto.SecurityDtos.SecurityAlertDto;
import com.trusttrace.backend.entity.AlertStatus;
import com.trusttrace.backend.entity.IdentityEvent;
import com.trusttrace.backend.entity.RiskLevel;
import com.trusttrace.backend.entity.RiskPrediction;
import com.trusttrace.backend.entity.Role;
import com.trusttrace.backend.entity.SecurityAlert;
import com.trusttrace.backend.entity.UserAccount;
import com.trusttrace.backend.repository.IdentityEventRepository;
import com.trusttrace.backend.repository.RiskPredictionRepository;
import com.trusttrace.backend.repository.SecurityAlertRepository;
import com.trusttrace.backend.security.TrustTracePrincipal;
import com.trusttrace.backend.service.AlertService;
import com.trusttrace.backend.service.DtoMapperService;
import java.lang.reflect.Proxy;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class AlertServiceTest {

    private List<SecurityAlert> savedAlerts;
    private AlertService alertService;

    @BeforeEach
    void setUp() {
        savedAlerts = new ArrayList<>();

        SecurityAlertRepository alertRepository = (SecurityAlertRepository) Proxy.newProxyInstance(
                SecurityAlertRepository.class.getClassLoader(),
                new Class<?>[] { SecurityAlertRepository.class },
                (proxy, method, args) -> {
                    switch (method.getName()) {
                        case "findByEvent_Id" -> {
                            Long eventRowId = (Long) args[0];
                            return savedAlerts.stream()
                                    .filter(a -> a.getEvent() != null && eventRowId.equals(a.getEvent().getId()))
                                    .findFirst();
                        }
                        case "findFirstByAccountIdAndSimulatedFalseAndStatusNotInOrderByCreatedAtDesc" -> {
                            String accountId = (String) args[0];
                            @SuppressWarnings("unchecked")
                            Collection<AlertStatus> resolved = (Collection<AlertStatus>) args[1];
                            return savedAlerts.stream()
                                    .filter(a -> accountId.equals(a.getAccountId())
                                            && !a.isSimulated()
                                            && !resolved.contains(a.getStatus()))
                                    .sorted((a, b) -> b.getCreatedAt().compareTo(a.getCreatedAt()))
                                    .findFirst();
                        }
                        case "findFirstByAccountIdAndSimulatedTrueAndUserAccount_IdAndStatusNotInOrderByCreatedAtDesc" -> {
                            String accountId = (String) args[0];
                            Long userId = (Long) args[1];
                            @SuppressWarnings("unchecked")
                            Collection<AlertStatus> resolved = (Collection<AlertStatus>) args[2];
                            return savedAlerts.stream()
                                    .filter(a -> accountId.equals(a.getAccountId())
                                            && a.isSimulated()
                                            && a.getUserAccount() != null
                                            && userId.equals(a.getUserAccount().getId())
                                            && !resolved.contains(a.getStatus()))
                                    .sorted((a, b) -> b.getCreatedAt().compareTo(a.getCreatedAt()))
                                    .findFirst();
                        }
                        case "findFirstByAccountIdAndSimulatedTrueAndStatusNotInOrderByCreatedAtDesc" -> {
                            String accountId = (String) args[0];
                            @SuppressWarnings("unchecked")
                            Collection<AlertStatus> resolved = (Collection<AlertStatus>) args[1];
                            return savedAlerts.stream()
                                    .filter(a -> accountId.equals(a.getAccountId())
                                            && a.isSimulated()
                                            && !resolved.contains(a.getStatus()))
                                    .sorted((a, b) -> b.getCreatedAt().compareTo(a.getCreatedAt()))
                                    .findFirst();
                        }
                        case "findByAlertId" -> {
                            String alertId = (String) args[0];
                            return savedAlerts.stream()
                                    .filter(a -> alertId.equals(a.getAlertId()))
                                    .findFirst();
                        }
                        case "save", "saveAndFlush" -> {
                            SecurityAlert alert = (SecurityAlert) args[0];
                            if (alert.getAlertId() == null) {
                                alert.setAlertId("ALT-TEST-" + (savedAlerts.size() + 1));
                            }
                            if (alert.getCreatedAt() == null) {
                                alert.setCreatedAt(Instant.now());
                            }
                            alert.setUpdatedAt(Instant.now());
                            if (alert.getId() == null) {
                                ReflectionTestUtils.setField(alert, "id", (long) (savedAlerts.size() + 1));
                                savedAlerts.add(alert);
                            }
                            return alert;
                        }
                        default -> throw new UnsupportedOperationException("Unexpected method: " + method.getName());
                    }
                }
        );

        IdentityEventRepository eventRepository = (IdentityEventRepository) Proxy.newProxyInstance(
                IdentityEventRepository.class.getClassLoader(),
                new Class<?>[] { IdentityEventRepository.class },
                (proxy, method, args) -> {
                    throw new UnsupportedOperationException("Unexpected method: " + method.getName());
                }
        );

        RiskPredictionRepository predictionRepository = (RiskPredictionRepository) Proxy.newProxyInstance(
                RiskPredictionRepository.class.getClassLoader(),
                new Class<?>[] { RiskPredictionRepository.class },
                (proxy, method, args) -> {
                    throw new UnsupportedOperationException("Unexpected method: " + method.getName());
                }
        );

        alertService = new AlertService(
                alertRepository,
                eventRepository,
                predictionRepository,
                new DtoMapperService(new ObjectMapper())
        );
    }

    private IdentityEvent buildEvent(Long rowId, String eventId, String accountId, boolean simulated) {
        IdentityEvent event = new IdentityEvent();
        ReflectionTestUtils.setField(event, "id", rowId);
        event.setEventId(eventId);
        event.setAccountId(accountId);
        event.setEventType("login");
        event.setSimulated(simulated);
        UserAccount user = new UserAccount();
        ReflectionTestUtils.setField(user, "id", 1L);
        event.setUserAccount(user);
        return event;
    }

    private RiskPrediction buildPrediction(RiskLevel level, double score, boolean thresholdCrossed, boolean simulated) {
        RiskPrediction prediction = new RiskPrediction();
        prediction.setRiskLevel(level);
        prediction.setAccountRiskScore(score);
        prediction.setAccountThreshold(0.57);
        prediction.setAccountThresholdCrossed(thresholdCrossed);
        prediction.setMessage(thresholdCrossed
                ? "Account risk threshold crossed. Further investigation recommended."
                : "Account risk score is below the configured threshold.");
        prediction.setSimulated(simulated);
        return prediction;
    }

    @Test
    void highRiskSimulatedEventGeneratesAlertWithSimulatedTrue() {
        IdentityEvent event = buildEvent(101L, "SIM-HIGH-1", "SIM_ACC_103", true);
        RiskPrediction prediction = buildPrediction(RiskLevel.HIGH, 0.8792, false, true);

        alertService.createAlertIfWarranted(event, prediction);

        assertThat(savedAlerts).hasSize(1);
        SecurityAlert saved = savedAlerts.get(0);
        assertThat(saved.isSimulated()).isTrue();
        assertThat(saved.getRiskLevel()).isEqualTo(RiskLevel.HIGH);
        assertThat(saved.getStatus()).isEqualTo(AlertStatus.NEW);
        assertThat(saved.getAccountId()).isEqualTo("SIM_ACC_103");
        assertThat(saved.getEvent()).isSameAs(event);
    }

    @Test
    void simulatedEventCrossingAccountThresholdGeneratesAlertWithSimulatedTrue() {
        IdentityEvent event = buildEvent(102L, "SIM-THRESH-1", "SIM_ACC_105", true);
        RiskPrediction prediction = buildPrediction(RiskLevel.MEDIUM, 0.58, true, true);

        alertService.createAlertIfWarranted(event, prediction);

        assertThat(savedAlerts).hasSize(1);
        SecurityAlert saved = savedAlerts.get(0);
        assertThat(saved.isSimulated()).isTrue();
        assertThat(saved.getRiskLevel()).isEqualTo(RiskLevel.MEDIUM);
        assertThat(saved.getAccountId()).isEqualTo("SIM_ACC_105");
    }

    @Test
    void lowRiskSimulatedEventDoesNotGenerateAlert() {
        IdentityEvent event = buildEvent(103L, "SIM-LOW-1", "SIM_ACC_101", true);
        RiskPrediction prediction = buildPrediction(RiskLevel.LOW, 0.08, false, true);

        alertService.createAlertIfWarranted(event, prediction);

        assertThat(savedAlerts).isEmpty();
    }

    @Test
    void highRiskRealEventGeneratesAlertWithSimulatedFalse() {
        IdentityEvent event = buildEvent(201L, "EVT-HIGH-1", "USR-001", false);
        RiskPrediction prediction = buildPrediction(RiskLevel.HIGH, 0.85, true, false);

        alertService.createAlertIfWarranted(event, prediction);

        assertThat(savedAlerts).hasSize(1);
        SecurityAlert saved = savedAlerts.get(0);
        assertThat(saved.isSimulated()).isFalse();
        assertThat(saved.getRiskLevel()).isEqualTo(RiskLevel.HIGH);
        assertThat(saved.getAccountId()).isEqualTo("USR-001");
    }

    @Test
    void lowRiskRealEventDoesNotGenerateAlert() {
        IdentityEvent event = buildEvent(202L, "EVT-LOW-1", "USR-001", false);
        RiskPrediction prediction = buildPrediction(RiskLevel.LOW, 0.12, false, false);

        alertService.createAlertIfWarranted(event, prediction);

        assertThat(savedAlerts).isEmpty();
    }

    @Test
    void duplicateAlertsArePreventedForSameEvent() {
        IdentityEvent event = buildEvent(301L, "SIM-DUP-1", "SIM_ACC_104", true);
        RiskPrediction prediction = buildPrediction(RiskLevel.HIGH, 0.91, true, true);

        alertService.createAlertIfWarranted(event, prediction);
        alertService.createAlertIfWarranted(event, prediction);

        assertThat(savedAlerts).hasSize(1);
        assertThat(savedAlerts.get(0).isSimulated()).isTrue();
    }

    @Test
    void acknowledgingNewSimulatedAlertMovesStatusToResolved() {
        IdentityEvent event = buildEvent(401L, "SIM-ACK-1", "SIM_ACC_105", true);
        RiskPrediction prediction = buildPrediction(RiskLevel.HIGH, 0.88, true, true);
        alertService.createAlertIfWarranted(event, prediction);
        String alertId = savedAlerts.get(0).getAlertId();

        TrustTracePrincipal owner = new TrustTracePrincipal(
                1L, "USR-OWNER", "owner@example.com", "Owner", Role.USER, "tok-1", Instant.now().plusSeconds(3600)
        );

        SecurityAlertDto updated = alertService.acknowledgeAlert(alertId, owner);
        assertThat(updated.status()).isEqualTo(AlertStatus.RESOLVED);
        assertThat(updated.acknowledged()).isTrue();
        assertThat(savedAlerts.get(0).getStatus()).isEqualTo(AlertStatus.RESOLVED);
    }

    @Test
    void acknowledgingInvestigatingSimulatedAlertMovesStatusToResolved() {
        IdentityEvent event = buildEvent(402L, "SIM-ACK-2", "SIM_ACC_106", true);
        RiskPrediction prediction = buildPrediction(RiskLevel.HIGH, 0.88, true, true);
        alertService.createAlertIfWarranted(event, prediction);
        SecurityAlert stored = savedAlerts.get(0);
        stored.setStatus(AlertStatus.INVESTIGATING);

        TrustTracePrincipal owner = new TrustTracePrincipal(
                1L, "USR-OWNER", "owner@example.com", "Owner", Role.USER, "tok-2", Instant.now().plusSeconds(3600)
        );

        SecurityAlertDto updated = alertService.acknowledgeAlert(stored.getAlertId(), owner);
        assertThat(updated.status()).isEqualTo(AlertStatus.RESOLVED);
        assertThat(updated.acknowledged()).isTrue();
        assertThat(stored.getStatus()).isEqualTo(AlertStatus.RESOLVED);
    }

    @Test
    void acknowledgingNewRealAlertStillMovesStatusToInvestigating() {
        IdentityEvent event = buildEvent(403L, "EVT-ACK-1", "USR-REAL", false);
        RiskPrediction prediction = buildPrediction(RiskLevel.HIGH, 0.86, true, false);
        alertService.createAlertIfWarranted(event, prediction);
        String alertId = savedAlerts.get(0).getAlertId();

        TrustTracePrincipal affectedUser = new TrustTracePrincipal(
                1L, "USR-REAL", "real@example.com", "Real User", Role.USER, "tok-3", Instant.now().plusSeconds(3600)
        );

        SecurityAlertDto updated = alertService.acknowledgeAlert(alertId, affectedUser);
        assertThat(updated.status()).isEqualTo(AlertStatus.INVESTIGATING);
        assertThat(updated.acknowledged()).isTrue();
        assertThat(savedAlerts.get(0).getStatus()).isEqualTo(AlertStatus.INVESTIGATING);
    }

    @Test
    void consecutiveHighRiskEventsCorrelateIntoSingleActiveIncidentAndTrackPeakRisk() {
        IdentityEvent event1 = buildEvent(501L, "EVT-CORR-1", "USR-CORR", false);
        RiskPrediction pred1 = buildPrediction(RiskLevel.MEDIUM, 0.64, true, false);
        alertService.createAlertIfWarranted(event1, pred1);

        assertThat(savedAlerts).hasSize(1);
        SecurityAlert initial = savedAlerts.get(0);
        Instant firstUpdatedAt = initial.getUpdatedAt();
        assertThat(initial.getRiskScore()).isEqualTo(0.64);
        assertThat(initial.getRiskLevel()).isEqualTo(RiskLevel.MEDIUM);

        IdentityEvent event2 = buildEvent(502L, "EVT-CORR-2", "USR-CORR", false);
        RiskPrediction pred2 = buildPrediction(RiskLevel.HIGH, 0.91, true, false);
        alertService.createAlertIfWarranted(event2, pred2);

        // Must correlate into the existing active incident rather than creating a duplicate alert
        assertThat(savedAlerts).hasSize(1);
        SecurityAlert correlated = savedAlerts.get(0);
        assertThat(correlated.getRiskScore()).isEqualTo(0.91);
        assertThat(correlated.getRiskLevel()).isEqualTo(RiskLevel.HIGH);
        assertThat(correlated.getPrediction()).isSameAs(pred2);
        assertThat(correlated.getUpdatedAt()).isAfterOrEqualTo(firstUpdatedAt);
        assertThat(correlated.getAssociatedEventsJson()).contains("EVT-CORR-1", "EVT-CORR-2");

        // Lower subsequent score still appends eventId without downgrading peak score or severity
        IdentityEvent event3 = buildEvent(503L, "EVT-CORR-3", "USR-CORR", false);
        RiskPrediction pred3 = buildPrediction(RiskLevel.MEDIUM, 0.72, true, false);
        alertService.createAlertIfWarranted(event3, pred3);

        assertThat(savedAlerts).hasSize(1);
        assertThat(correlated.getRiskScore()).isEqualTo(0.91);
        assertThat(correlated.getRiskLevel()).isEqualTo(RiskLevel.HIGH);
        assertThat(correlated.getAssociatedEventsJson()).contains("EVT-CORR-1", "EVT-CORR-2", "EVT-CORR-3");
    }

    @Test
    void resolvedIncidentDoesNotCorrelateSubsequentHighRiskEvent() {
        IdentityEvent event1 = buildEvent(601L, "EVT-RES-1", "USR-RES-CORR", false);
        RiskPrediction pred1 = buildPrediction(RiskLevel.HIGH, 0.85, true, false);
        alertService.createAlertIfWarranted(event1, pred1);
        assertThat(savedAlerts).hasSize(1);

        savedAlerts.get(0).setStatus(AlertStatus.RESOLVED);

        IdentityEvent event2 = buildEvent(602L, "EVT-RES-2", "USR-RES-CORR", false);
        RiskPrediction pred2 = buildPrediction(RiskLevel.HIGH, 0.89, true, false);
        alertService.createAlertIfWarranted(event2, pred2);

        assertThat(savedAlerts).hasSize(2);
    }
}
