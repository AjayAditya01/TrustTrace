package com.trusttrace.backend.ml;

import com.trusttrace.backend.entity.IdentityEvent;
import com.trusttrace.backend.entity.RiskPrediction;
import com.trusttrace.backend.entity.UserAccount;
import com.trusttrace.backend.ml.MlPredictRequest.MlHistoricalEvent;
import com.trusttrace.backend.repository.IdentityEventRepository;
import com.trusttrace.backend.repository.RiskPredictionRepository;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import org.springframework.stereotype.Service;

/**
 * Constructs strict pre-event history and previous model score payloads
 * matching ml-engine's IdentityEventRequest schema without fabricating events.
 */
@Service
public class HistoricalFeatureService {

    private final IdentityEventRepository eventRepository;
    private final RiskPredictionRepository predictionRepository;

    public HistoricalFeatureService(
            IdentityEventRepository eventRepository,
            RiskPredictionRepository predictionRepository
    ) {
        this.eventRepository = eventRepository;
        this.predictionRepository = predictionRepository;
    }

    public MlPredictRequest buildLivePredictRequest(
            IdentityEvent currentEvent,
            UserAccount user,
            String activeModelVersion
    ) {
        return buildLivePredictRequest(currentEvent, user, activeModelVersion, null);
    }

    public MlPredictRequest buildLivePredictRequest(
            IdentityEvent currentEvent,
            UserAccount user,
            String activeModelVersion,
            Instant previousSuccessfulLoginFallback
    ) {
        Instant currentTs = currentEvent.getEventTimestamp().truncatedTo(ChronoUnit.MICROS);

        // Retrieve strictly prior genuine events for this account, excluding the current event
        // even if sub-microsecond timestamps were truncated on DB persistence.
        List<IdentityEvent> priorEvents = eventRepository
                .findByAccountIdAndSimulatedFalseAndEventTimestampBeforeOrderByEventTimestampAsc(
                        currentEvent.getAccountId(),
                        currentTs
                ).stream()
                .filter(e -> !e.getEventId().equals(currentEvent.getEventId())
                        && e.getEventTimestamp().isBefore(currentTs))
                .toList();

        List<MlHistoricalEvent> history = priorEvents.stream()
                .map(e -> new MlHistoricalEvent(
                        e.getEventTimestamp().toString(),
                        e.getEventType(),
                        resolveHistoricalFailedAttempts(e)
                ))
                .toList();

        boolean historyHasLogin = priorEvents.stream()
                .anyMatch(e -> "login".equals(e.getEventType()));

        String lastLoginAt = resolveLastLoginAnchor(
                historyHasLogin,
                currentEvent.getAccountId(),
                currentTs,
                user,
                previousSuccessfulLoginFallback
        );

        List<Double> previousScores = List.of();
        String previousVersion = null;
        if (activeModelVersion != null && !activeModelVersion.isBlank()) {
            List<RiskPrediction> priorPredictions = predictionRepository
                    .findPriorPredictionsByEventTimestamp(
                            currentEvent.getAccountId(),
                            activeModelVersion,
                            currentTs
                    ).stream()
                    .filter(p -> !p.getEventId().equals(currentEvent.getEventId()))
                    .toList();
            if (!priorPredictions.isEmpty()) {
                previousScores = priorPredictions.stream()
                        .map(RiskPrediction::getEventModelScore)
                        .toList();
                previousVersion = activeModelVersion;
            }
        }

        HistoricalFeatureSummary summary = extractHistoricalFeatureSummary(
                currentEvent.getAccountId(),
                currentTs
        );

        return new MlPredictRequest(
                currentEvent.getAccountId(),
                currentEvent.getEventId(),
                currentEvent.getEventTimestamp().toString(),
                currentEvent.getEventType(),
                currentEvent.isNewDevice() ? 1 : 0,
                currentEvent.isNewCountry() ? 1 : 0,
                currentEvent.getFailedLoginAttempts(),
                currentEvent.getIpRiskScore(),
                currentEvent.getDeviceTrustScore(),
                currentEvent.getGeoVelocityKmh(),
                currentEvent.isMfaSuccess() ? 1 : 0,
                lastLoginAt,
                history,
                previousScores,
                previousVersion,
                summary.failedMfaAttempts24h()
        );
    }

    /**
     * Resolves last_login_at when history lacks a prior login event so first-time logins
     * satisfy ml-engine's validation without inserting synthetic events into H2.
     */
    private String resolveLastLoginAnchor(
            boolean historyHasLogin,
            String accountId,
            Instant currentTs,
            UserAccount user,
            Instant previousSuccessfulLoginFallback
    ) {
        if (historyHasLogin) {
            return null;
        }

        List<IdentityEvent> priorSuccessful = eventRepository
                .findPreviousSuccessfulLogins(accountId, currentTs);
        if (!priorSuccessful.isEmpty()) {
            return priorSuccessful.get(0).getEventTimestamp().toString();
        }

        if (previousSuccessfulLoginFallback != null && previousSuccessfulLoginFallback.isBefore(currentTs)) {
            return previousSuccessfulLoginFallback.toString();
        }

        if (user != null && user.getLastSuccessfulLoginAt() != null
                && user.getLastSuccessfulLoginAt().isBefore(currentTs)) {
            return user.getLastSuccessfulLoginAt().toString();
        }

        if (user != null && user.getCreatedAt() != null
                && user.getCreatedAt().isBefore(currentTs)) {
            return user.getCreatedAt().toString();
        }

        return currentTs.minusSeconds(60).toString();
    }

    /**
     * Counts genuine password-login failures (24h and 72h) and discrete MFA failures (24h)
     * strictly preceding {@code currentTimestamp}.
     */
    public HistoricalFeatureSummary extractHistoricalFeatureSummary(String accountId, Instant currentTimestamp) {
        Instant window24hStart = currentTimestamp.minus(24, ChronoUnit.HOURS);
        Instant window72hStart = currentTimestamp.minus(72, ChronoUnit.HOURS);

        int failedAttempts24h = Math.toIntExact(
                eventRepository.sumFailedLoginAttemptsInWindow(accountId, window24hStart, currentTimestamp)
        );
        int failedAttempts72h = Math.toIntExact(
                eventRepository.sumFailedLoginAttemptsInWindow(accountId, window72hStart, currentTimestamp)
        );
        int failedMfaAttempts24h = Math.toIntExact(
                eventRepository.countFailedMfaAttemptsInWindow(accountId, window24hStart, currentTimestamp)
        );
        return new HistoricalFeatureSummary(failedAttempts24h, failedAttempts72h, failedMfaAttempts24h);
    }

    private int resolveHistoricalFailedAttempts(IdentityEvent priorEvent) {
        if ("login".equals(priorEvent.getEventType())) {
            if (priorEvent.isMfaFailure() || Boolean.TRUE.equals(priorEvent.getLoginSuccessful())) {
                return 0;
            }
            if (Boolean.FALSE.equals(priorEvent.getLoginSuccessful())) {
                return Math.max(priorEvent.getFailedLoginAttempts(), 1);
            }
        }
        return Math.max(priorEvent.getFailedLoginAttempts(), 0);
    }
}
