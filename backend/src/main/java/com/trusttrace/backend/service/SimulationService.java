package com.trusttrace.backend.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.trusttrace.backend.dto.SecurityDtos.SimulationHistoryEventInput;
import com.trusttrace.backend.dto.SecurityDtos.SimulationHistoryItemDto;
import com.trusttrace.backend.dto.SecurityDtos.SimulationRequestDto;
import com.trusttrace.backend.dto.SecurityDtos.ThreatAssessmentDto;
import com.trusttrace.backend.entity.IdentityEvent;
import com.trusttrace.backend.entity.PredictionStatus;
import com.trusttrace.backend.entity.RiskPrediction;
import com.trusttrace.backend.exception.ApiException;
import com.trusttrace.backend.exception.MlServiceUnavailableException;
import com.trusttrace.backend.ml.MlEngineClient;
import com.trusttrace.backend.ml.MlPredictRequest;
import com.trusttrace.backend.ml.MlPredictRequest.MlHistoricalEvent;
import com.trusttrace.backend.ml.MlPredictResponse;
import com.trusttrace.backend.repository.IdentityEventRepository;
import com.trusttrace.backend.repository.RiskPredictionRepository;
import com.trusttrace.backend.repository.UserAccountRepository;
import com.trusttrace.backend.security.TrustTracePrincipal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SimulationService {

    private final IdentityEventRepository eventRepository;
    private final RiskPredictionRepository predictionRepository;
    private final UserAccountRepository userAccountRepository;
    private final MlEngineClient mlEngineClient;
    private final EventPersistenceHelper persistenceHelper;
    private final DtoMapperService mapper;

    public SimulationService(
            IdentityEventRepository eventRepository,
            RiskPredictionRepository predictionRepository,
            UserAccountRepository userAccountRepository,
            MlEngineClient mlEngineClient,
            EventPersistenceHelper persistenceHelper,
            DtoMapperService mapper
    ) {
        this.eventRepository = eventRepository;
        this.predictionRepository = predictionRepository;
        this.userAccountRepository = userAccountRepository;
        this.mlEngineClient = mlEngineClient;
        this.persistenceHelper = persistenceHelper;
        this.mapper = mapper;
    }

    public ThreatAssessmentDto runSimulation(
            SimulationRequestDto request,
            TrustTracePrincipal principal
    ) {
        Instant eventTimestamp = parseFlexibleTimestamp(request.timestamp());
        String eventId = (request.eventId() != null && !request.eventId().isBlank())
                ? request.eventId().trim() + "-" + UUID.randomUUID().toString().substring(0, 4).toUpperCase()
                : "SIM-" + UUID.randomUUID().toString().substring(0, 10).toUpperCase();

        List<SimulationHistoryEventInput> rawHistory =
                request.history() != null ? request.history() : List.of();

        List<MlHistoricalEvent> mlHistory = rawHistory.stream()
                .map(h -> new MlHistoricalEvent(
                        parseFlexibleTimestamp(h.timestamp()).toString(),
                        h.event_type(),
                        h.failed_login_attempts()
                ))
                .toList();

        boolean historyHasLogin = mlHistory.stream().anyMatch(h -> "login".equals(h.eventType()));
        String lastLoginIso = null;
        if (request.lastLoginAt() != null && !request.lastLoginAt().isBlank()) {
            lastLoginIso = parseFlexibleTimestamp(request.lastLoginAt()).toString();
        } else if (!historyHasLogin) {
            lastLoginIso = eventTimestamp.minusSeconds(3600).toString();
        }

        MlPredictRequest mlRequest = new MlPredictRequest(
                request.accountId(),
                eventId,
                eventTimestamp.toString(),
                request.eventType(),
                request.isNewDevice() ? 1 : 0,
                request.isNewCountry() ? 1 : 0,
                request.failedLoginAttempts(),
                request.ipRiskScore(),
                request.deviceTrustScore(),
                request.geoVelocityKmh(),
                request.mfaSuccess() ? 1 : 0,
                lastLoginIso,
                mlHistory,
                request.previousEventScores() != null ? request.previousEventScores() : List.of(),
                request.previousEventModelVersion()
        );

        IdentityEvent simEvent = new IdentityEvent();
        simEvent.setEventId(eventId);
        simEvent.setAccountId(request.accountId());
        simEvent.setUserAccount(userAccountRepository.findById(principal.id()).orElse(null));
        simEvent.setEventType(request.eventType());
        simEvent.setLoginSuccessful("login".equals(request.eventType()) ? request.mfaSuccess() && request.failedLoginAttempts() == 0 : null);
        simEvent.setEventTimestamp(eventTimestamp);
        simEvent.setNewDevice(request.isNewDevice());
        simEvent.setNewCountry(request.isNewCountry());
        simEvent.setFailedLoginAttempts(request.failedLoginAttempts());
        simEvent.setIpRiskScore(request.ipRiskScore());
        simEvent.setDeviceTrustScore(request.deviceTrustScore());
        simEvent.setGeoVelocityKmh(request.geoVelocityKmh());
        simEvent.setMfaSuccess(request.mfaSuccess());
        simEvent.setSimulated(true);
        simEvent.setScenarioKey(request.scenarioKey());
        simEvent.setPredictionStatus(PredictionStatus.PENDING);
        simEvent.setMetadataJson(mapper.toJson(request));

        IdentityEvent savedSimEvent = persistenceHelper.persistInitialEvent(simEvent);

        try {
            MlPredictResponse mlResponse = mlEngineClient.predictIdentityEvent(mlRequest, savedSimEvent.getEventId());
            RiskPrediction savedPrediction = persistenceHelper.persistPredictionResult(savedSimEvent.getId(), mlResponse);
            return mapper.toThreatAssessmentDto(savedPrediction);
        } catch (MlServiceUnavailableException ex) {
            persistenceHelper.markPredictionFailed(savedSimEvent.getId(), PredictionStatus.ML_UNAVAILABLE, ex.getMessage());
            throw ex;
        } catch (ApiException ex) {
            persistenceHelper.markPredictionFailed(savedSimEvent.getId(), PredictionStatus.FAILED, ex.getMessage());
            throw ex;
        }
    }

    @Transactional(readOnly = true)
    public List<SimulationHistoryItemDto> getSimulationHistory(TrustTracePrincipal principal) {
        List<RiskPrediction> simulatedPredictions = predictionRepository
                .findBySimulatedTrueOrderByPredictionTimestampDesc();

        return simulatedPredictions.stream()
                .filter(p -> principal.isAdmin()
                        || (p.getEvent().getUserAccount() != null
                        && p.getEvent().getUserAccount().getId().equals(principal.id())))
                .limit(30)
                .map(p -> {
                    IdentityEvent evt = p.getEvent();
                    SimulationRequestDto originalRequest = mapper.fromJson(
                            evt.getMetadataJson(),
                            new TypeReference<>() {},
                            new SimulationRequestDto(
                                    evt.getScenarioKey() != null ? evt.getScenarioKey() : "simulation",
                                    evt.getAccountId(),
                                    evt.getEventId(),
                                    evt.getEventTimestamp().toString(),
                                    evt.getEventType(),
                                    evt.isNewDevice(),
                                    evt.isNewCountry(),
                                    evt.getFailedLoginAttempts(),
                                    evt.getIpRiskScore(),
                                    evt.getDeviceTrustScore(),
                                    evt.getGeoVelocityKmh(),
                                    evt.isMfaSuccess(),
                                    null,
                                    List.of(),
                                    List.of(),
                                    null
                            )
                    );
                    return new SimulationHistoryItemDto(
                            evt.getEventId(),
                            evt.getScenarioKey() != null ? evt.getScenarioKey() : "simulation",
                            p.getPredictionTimestamp().toString(),
                            originalRequest,
                            mapper.toThreatAssessmentDto(p)
                    );
                })
                .toList();
    }

    private Instant parseFlexibleTimestamp(String raw) {
        try {
            return Instant.parse(raw.trim());
        } catch (Exception ignored) {
            try {
                return LocalDateTime.parse(raw.trim()).toInstant(ZoneOffset.UTC);
            } catch (Exception ex) {
                throw new ApiException(
                        HttpStatus.BAD_REQUEST,
                        "INVALID_TIMESTAMP",
                        "Timestamp must be ISO-8601 formatted (e.g. 2026-12-01T15:30:00Z or 2026-12-01T15:30:00)."
                );
            }
        }
    }
}
