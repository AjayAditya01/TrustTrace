package com.trusttrace.backend.service;

import com.trusttrace.backend.config.TrustTraceProperties;
import com.trusttrace.backend.dto.SecurityDtos.EventIngestResponse;
import com.trusttrace.backend.entity.IdentityEvent;
import com.trusttrace.backend.entity.PredictionStatus;
import com.trusttrace.backend.entity.RiskLevel;
import com.trusttrace.backend.entity.RiskPrediction;
import com.trusttrace.backend.entity.UserAccount;
import com.trusttrace.backend.ml.MlPredictResponse;
import com.trusttrace.backend.repository.IdentityEventRepository;
import com.trusttrace.backend.repository.RiskPredictionRepository;
import com.trusttrace.backend.repository.UserAccountRepository;
import com.trusttrace.backend.util.RiskLevelMapper;
import java.time.Instant;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EventPersistenceHelper {

    private final IdentityEventRepository eventRepository;
    private final RiskPredictionRepository predictionRepository;
    private final UserAccountRepository userAccountRepository;
    private final DeviceService deviceService;
    private final AlertService alertService;
    private final DtoMapperService mapper;
    private final TrustTraceProperties properties;

    public EventPersistenceHelper(
            IdentityEventRepository eventRepository,
            RiskPredictionRepository predictionRepository,
            UserAccountRepository userAccountRepository,
            DeviceService deviceService,
            AlertService alertService,
            DtoMapperService mapper,
            TrustTraceProperties properties
    ) {
        this.eventRepository = eventRepository;
        this.predictionRepository = predictionRepository;
        this.userAccountRepository = userAccountRepository;
        this.deviceService = deviceService;
        this.alertService = alertService;
        this.mapper = mapper;
        this.properties = properties;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public IdentityEvent persistInitialEvent(IdentityEvent event) {
        IdentityEvent saved = eventRepository.save(event);
        boolean isFailedLogin = "login".equals(saved.getEventType())
                && Boolean.FALSE.equals(saved.getLoginSuccessful());
        if (!isFailedLogin) {
            deviceService.recordDeviceObservation(saved);
        }
        return saved;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void markPredictionFailed(Long eventRowId, PredictionStatus status, String errorMessage) {
        eventRepository.findById(eventRowId).ifPresent(evt -> {
            evt.setPredictionStatus(status);
            evt.setPredictionError(truncate(errorMessage, 480));
            eventRepository.save(evt);
        });
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public RiskPrediction persistPredictionResult(Long eventRowId, MlPredictResponse mlResponse) {
        IdentityEvent event = eventRepository.findById(eventRowId)
                .orElseThrow();

        var existing = predictionRepository.findByEventId(event.getEventId());
        if (existing.isPresent()) {
            return existing.get();
        }

        double effectiveThreshold = resolveRiskThreshold(mlResponse.accountThreshold());
        boolean thresholdCrossed = mlResponse.accountRiskScore() >= effectiveThreshold;

        RiskLevel riskLevel = RiskLevelMapper.fromPrediction(
                mlResponse.eventModelScore(),
                mlResponse.accountRiskScore(),
                effectiveThreshold,
                thresholdCrossed
        );

        RiskPrediction prediction = new RiskPrediction();
        prediction.setAccountId(event.getAccountId());
        prediction.setEvent(event);
        prediction.setEventId(event.getEventId());
        prediction.setEventModelScore(mlResponse.eventModelScore());
        prediction.setAccountRiskScore(mlResponse.accountRiskScore());
        prediction.setAccountThreshold(effectiveThreshold);
        prediction.setAccountThresholdCrossed(thresholdCrossed);
        prediction.setRiskLevel(riskLevel);
        prediction.setModelName(mlResponse.model());
        prediction.setModelVersion(mlResponse.modelVersion());
        prediction.setPredictionType(
                mlResponse.predictionType() != null ? mlResponse.predictionType() : "event_level_temporal"
        );
        prediction.setEventScoreInterpretation(
                mlResponse.eventScoreInterpretation() != null
                        ? mlResponse.eventScoreInterpretation()
                        : "Uncalibrated Random Forest class-1 score, not a calibrated probability of fraud."
        );
        prediction.setAccountAssessmentScope(
                mlResponse.accountAssessmentScope() != null
                        ? mlResponse.accountAssessmentScope()
                        : "Current event and previously supplied event scores only."
        );
        prediction.setHistoricalFeaturesJson(mapper.toJson(mlResponse.historicalFeatures()));
        prediction.setCalculatedFeaturesJson(mapper.toJson(mlResponse.calculatedFeatures()));
        prediction.setObservedSignalsJson(mapper.toJson(mlResponse.observedSignals()));
        String message = resolvePredictionMessage(thresholdCrossed, mlResponse);
        prediction.setMessage(message);
        prediction.setSimulated(event.isSimulated());
        prediction.setPredictionTimestamp(Instant.now());

        RiskPrediction savedPrediction = predictionRepository.save(prediction);

        event.setPredictionStatus(PredictionStatus.SCORED);
        event.setPredictionError(null);
        eventRepository.save(event);

        if (!event.isSimulated()
                && "login".equals(event.getEventType())
                && Boolean.TRUE.equals(event.getLoginSuccessful())
                && event.getUserAccount() != null) {
            UserAccount ua = event.getUserAccount();
            if (ua.getLastSuccessfulLoginAt() == null
                    || event.getEventTimestamp().isAfter(ua.getLastSuccessfulLoginAt())) {
                ua.setLastSuccessfulLoginAt(event.getEventTimestamp());
                userAccountRepository.save(ua);
            }
        }

        alertService.createAlertIfWarranted(event, savedPrediction);
        return savedPrediction;
    }

    @Transactional(readOnly = true)
    public EventIngestResponse buildIngestResponse(String eventId) {
        IdentityEvent evt = eventRepository.findByEventId(eventId).orElseThrow();
        RiskPrediction pred = predictionRepository.findByEventId(eventId).orElseThrow();
        return new EventIngestResponse(
                mapper.toEventDto(evt, pred),
                mapper.toThreatAssessmentDto(pred)
        );
    }

    private double resolveRiskThreshold(Double mlAccountThreshold) {
        if (properties != null && properties.ml() != null && properties.ml().riskThreshold() > 0.0) {
            return properties.ml().riskThreshold();
        }
        return mlAccountThreshold != null ? mlAccountThreshold : 0.57;
    }

    private String resolvePredictionMessage(boolean thresholdCrossed, MlPredictResponse mlResponse) {
        boolean mlCrossed = Boolean.TRUE.equals(mlResponse.accountThresholdCrossed());
        if (thresholdCrossed != mlCrossed || mlResponse.message() == null || mlResponse.message().isBlank()) {
            return thresholdCrossed
                    ? "Account risk threshold crossed. Further investigation recommended."
                    : "Account risk score is below the configured threshold.";
        }
        return mlResponse.message();
    }

    private String truncate(String val, int maxLen) {
        if (val == null) return null;
        return val.length() <= maxLen ? val : val.substring(0, maxLen);
    }
}
