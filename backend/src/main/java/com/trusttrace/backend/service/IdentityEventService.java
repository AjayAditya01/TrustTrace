package com.trusttrace.backend.service;

import com.trusttrace.backend.dto.SecurityDtos.EventIngestResponse;
import com.trusttrace.backend.dto.SecurityDtos.IdentityEventDto;
import com.trusttrace.backend.dto.SecurityDtos.IngestEventRequest;
import com.trusttrace.backend.dto.SecurityDtos.PaginatedResponse;
import com.trusttrace.backend.dto.SecurityDtos.ThreatAssessmentDto;
import com.trusttrace.backend.entity.IdentityEvent;
import com.trusttrace.backend.entity.PredictionStatus;
import com.trusttrace.backend.entity.RiskLevel;
import com.trusttrace.backend.entity.RiskPrediction;
import com.trusttrace.backend.entity.UserAccount;
import com.trusttrace.backend.exception.ApiException;
import com.trusttrace.backend.exception.MlServiceUnavailableException;
import com.trusttrace.backend.ml.HistoricalFeatureService;
import com.trusttrace.backend.ml.MlEngineClient;
import com.trusttrace.backend.ml.MlHealthResponse;
import com.trusttrace.backend.ml.MlPredictRequest;
import com.trusttrace.backend.ml.MlPredictResponse;
import com.trusttrace.backend.repository.IdentityEventRepository;
import com.trusttrace.backend.repository.RiskPredictionRepository;
import com.trusttrace.backend.repository.TrackedDeviceRepository;
import com.trusttrace.backend.repository.UserAccountRepository;
import com.trusttrace.backend.security.TrustTracePrincipal;
import jakarta.persistence.criteria.Predicate;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class IdentityEventService {

    private static final Logger log = LoggerFactory.getLogger(IdentityEventService.class);

    private final IdentityEventRepository eventRepository;
    private final RiskPredictionRepository predictionRepository;
    private final UserAccountRepository userAccountRepository;
    private final TrackedDeviceRepository deviceRepository;
    private final HistoricalFeatureService historicalFeatureService;
    private final MlEngineClient mlEngineClient;
    private final EventPersistenceHelper persistenceHelper;
    private final DtoMapperService mapper;

    public IdentityEventService(
            IdentityEventRepository eventRepository,
            RiskPredictionRepository predictionRepository,
            UserAccountRepository userAccountRepository,
            TrackedDeviceRepository deviceRepository,
            HistoricalFeatureService historicalFeatureService,
            MlEngineClient mlEngineClient,
            EventPersistenceHelper persistenceHelper,
            DtoMapperService mapper
    ) {
        this.eventRepository = eventRepository;
        this.predictionRepository = predictionRepository;
        this.userAccountRepository = userAccountRepository;
        this.deviceRepository = deviceRepository;
        this.historicalFeatureService = historicalFeatureService;
        this.mlEngineClient = mlEngineClient;
        this.persistenceHelper = persistenceHelper;
        this.mapper = mapper;
    }

    public EventIngestResponse ingestLiveEvent(
            IngestEventRequest request,
            TrustTracePrincipal principal
    ) {
        UserAccount targetUser = resolveTargetUser(request.accountId(), principal);
        String accountId = (request.accountId() != null && !request.accountId().isBlank() && principal.isAdmin())
                ? request.accountId().trim()
                : targetUser.getPublicId();

        if (request.eventId() != null && !request.eventId().isBlank()
                && eventRepository.findByEventId(request.eventId().trim()).isPresent()) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "DUPLICATE_EVENT_ID",
                    "An event with this eventId already exists."
            );
        }

        IdentityEvent event = new IdentityEvent();
        event.setEventId(
                request.eventId() != null && !request.eventId().isBlank()
                        ? request.eventId().trim()
                        : "EVT-" + UUID.randomUUID().toString().substring(0, 10).toUpperCase()
        );
        event.setAccountId(accountId);
        event.setUserAccount(targetUser);
        event.setEventType(request.eventType());
        if ("login".equals(request.eventType())) {
            boolean success = request.loginSuccessful() != null
                    ? request.loginSuccessful()
                    : (request.failedLoginAttempts() == 0 && request.mfaSuccess());
            event.setLoginSuccessful(success);
        } else {
            event.setLoginSuccessful(null);
        }
        event.setEventTimestamp((request.timestamp() != null ? request.timestamp() : Instant.now())
                .truncatedTo(ChronoUnit.MICROS));
        event.setIpAddress(request.ipAddress());
        event.setCountry(request.country());
        event.setLocation(request.location());
        event.setDeviceId(request.deviceId());
        event.setDeviceName(request.deviceName());
        event.setBrowser(request.browser());
        event.setOperatingSystem(request.operatingSystem());
        event.setNewDevice(request.isNewDevice());
        event.setNewCountry(request.isNewCountry());
        event.setFailedLoginAttempts(request.failedLoginAttempts());
        event.setIpRiskScore(request.ipRiskScore());
        event.setDeviceTrustScore(request.deviceTrustScore());
        event.setGeoVelocityKmh(request.geoVelocityKmh());
        event.setMfaSuccess(request.mfaSuccess());
        event.setSimulated(false);
        event.setPredictionStatus(PredictionStatus.PENDING);
        event.setMetadataJson(request.metadataJson());

        IdentityEvent savedEvent = persistenceHelper.persistInitialEvent(event);
        scorePersistedEvent(savedEvent, targetUser);
        return persistenceHelper.buildIngestResponse(savedEvent.getEventId());
    }

    public void recordAuthenticatedLogin(
            Long userId,
            Instant loginTimestamp,
            String ipAddress,
            String userAgent,
            String deviceId,
            String deviceName,
            String browser,
            String operatingSystem,
            String loginAttemptId
    ) {
        recordAuthenticatedLogin(
                userId,
                loginTimestamp,
                null,
                ipAddress,
                userAgent,
                deviceId,
                deviceName,
                browser,
                operatingSystem,
                loginAttemptId
        );
    }

    /**
     * Records and ML-scores a successful genuine authentication event.
     * Preserves the event in ML_UNAVAILABLE/FAILED state without blocking login if ML scoring fails.
     */
    public void recordAuthenticatedLogin(
            Long userId,
            Instant loginTimestamp,
            Instant previousSuccessfulLoginAt,
            String ipAddress,
            String userAgent,
            String deviceId,
            String deviceName,
            String browser,
            String operatingSystem,
            String loginAttemptId
    ) {
        recordLoginAttempt(
                userId,
                true,
                false,
                loginTimestamp,
                previousSuccessfulLoginAt,
                ipAddress,
                userAgent,
                deviceId,
                deviceName,
                browser,
                operatingSystem,
                loginAttemptId
        );
    }

    /**
     * Records and ML-scores a genuine failed authentication attempt without enrolling the device as seen.
     * Preserves the event cleanly without interfering with the 401 authentication response.
     */
    public void recordFailedLogin(
            Long userId,
            Instant loginTimestamp,
            Instant previousSuccessfulLoginAt,
            String ipAddress,
            String userAgent,
            String deviceId,
            String deviceName,
            String browser,
            String operatingSystem,
            String loginAttemptId
    ) {
        recordLoginAttempt(
                userId,
                false,
                false,
                loginTimestamp,
                previousSuccessfulLoginAt,
                ipAddress,
                userAgent,
                deviceId,
                deviceName,
                browser,
                operatingSystem,
                loginAttemptId
        );
    }

    /**
     * Records a discrete MFA verification failure without bundling it into failed password attempts.
     */
    public void recordFailedMfaAttempt(
            Long userId,
            Instant verifyTimestamp,
            Instant previousSuccessfulLoginAt,
            String ipAddress,
            String userAgent,
            String deviceId,
            String deviceName,
            String browser,
            String operatingSystem,
            String loginAttemptId
    ) {
        recordLoginAttempt(
                userId,
                false,
                true,
                verifyTimestamp,
                previousSuccessfulLoginAt,
                ipAddress,
                userAgent,
                deviceId,
                deviceName,
                browser,
                operatingSystem,
                loginAttemptId
        );
    }

    /**
     * Counts consecutive failed genuine login attempts in the last 24 hours since the
     * account's most recent successful login event (or full 24h if none exists).
     */
    public int countRecentFailedLoginAttempts(String accountId, Instant atTimestamp) {
        Instant effectiveTimestamp = (atTimestamp != null ? atTimestamp : Instant.now())
                .truncatedTo(ChronoUnit.MICROS);
        Instant window24hStart = effectiveTimestamp.minus(24, ChronoUnit.HOURS);
        var previousSuccessLogins = eventRepository.findPreviousSuccessfulLogins(accountId, effectiveTimestamp);
        Instant consecutiveStart = window24hStart;
        if (!previousSuccessLogins.isEmpty()) {
            Instant lastSuccessAt = previousSuccessLogins.get(0).getEventTimestamp();
            if (lastSuccessAt.isAfter(window24hStart)) {
                consecutiveStart = lastSuccessAt;
            }
        }
        return Math.toIntExact(
                eventRepository.sumFailedLoginAttemptsInWindow(accountId, consecutiveStart, effectiveTimestamp)
        );
    }

    private void recordLoginAttempt(
            Long userId,
            boolean loginSuccessful,
            boolean mfaFailure,
            Instant loginTimestamp,
            Instant previousSuccessfulLoginAt,
            String ipAddress,
            String userAgent,
            String deviceId,
            String deviceName,
            String browser,
            String operatingSystem,
            String loginAttemptId
    ) {
        UserAccount user = userAccountRepository.findById(userId).orElse(null);
        if (user == null) {
            return;
        }

        String eventId = resolveLoginEventId(loginAttemptId);
        if (eventRepository.findByEventId(eventId).isPresent()) {
            return;
        }

        String resolvedBrowser = firstNonBlank(browser, parseBrowserFromUserAgent(userAgent));
        String resolvedOs = firstNonBlank(operatingSystem, parseOsFromUserAgent(userAgent));
        String resolvedDeviceId = truncate(firstNonBlank(deviceId, deriveDeviceIdFromUserAgent(userAgent)), 120);
        String resolvedDeviceName = truncate(
                firstNonBlank(deviceName, buildDeviceName(resolvedBrowser, resolvedOs)),
                150
        );
        String resolvedIp = truncate(nonBlank(ipAddress), 64);

        boolean isNewDevice = false;
        double deviceTrustScore = 0.85;
        if (resolvedDeviceId != null) {
            var existingDevice = deviceRepository.findByDeviceIdAndAccountId(resolvedDeviceId, user.getPublicId());
            if (existingDevice.isPresent()) {
                var tracked = existingDevice.get();
                deviceTrustScore = tracked.isTrusted()
                        ? Math.max(tracked.getTrustScore(), 0.70)
                        : Math.min(tracked.getTrustScore(), 0.45);
            } else if (!deviceRepository.findByAccountIdOrderByLastSeenAtDesc(user.getPublicId()).isEmpty()) {
                isNewDevice = true;
                deviceTrustScore = 0.45;
            }
        }

        Instant effectiveTimestamp = (loginTimestamp != null ? loginTimestamp : Instant.now())
                .truncatedTo(ChronoUnit.MICROS);
        int failedLoginAttempts = loginSuccessful
                ? countRecentFailedLoginAttempts(user.getPublicId(), effectiveTimestamp)
                : (mfaFailure ? 0 : 1);

        IdentityEvent event = new IdentityEvent();
        event.setEventId(eventId);
        event.setAccountId(user.getPublicId());
        event.setUserAccount(user);
        event.setEventType("login");
        event.setLoginSuccessful(loginSuccessful);
        event.setEventTimestamp(effectiveTimestamp);
        event.setIpAddress(resolvedIp);
        event.setDeviceId(resolvedDeviceId);
        event.setDeviceName(resolvedDeviceName);
        event.setBrowser(truncate(resolvedBrowser, 100));
        event.setOperatingSystem(truncate(resolvedOs, 100));
        event.setNewDevice(isNewDevice);
        event.setNewCountry(false);
        event.setFailedLoginAttempts(failedLoginAttempts);
        event.setIpRiskScore(isLoopbackOrLocalIp(resolvedIp) ? 0.05 : 0.12);
        event.setDeviceTrustScore(deviceTrustScore);
        event.setGeoVelocityKmh(0.0);
        event.setMfaSuccess(loginSuccessful);
        event.setMfaFailure(mfaFailure);
        event.setSimulated(false);
        event.setPredictionStatus(PredictionStatus.PENDING);

        IdentityEvent savedEvent = persistenceHelper.persistInitialEvent(event);
        try {
            scorePersistedEvent(savedEvent, user, previousSuccessfulLoginAt);
        } catch (ApiException ex) {
            log.warn("Login event {} preserved without ML score: {}",
                    savedEvent.getEventId(), ex.getMessage());
        }
    }

    /**
     * Idempotently retries ML scoring for an event that was preserved with ML_UNAVAILABLE/FAILED.
     * Returns the existing RiskPrediction if already scored to prevent duplicate predictions.
     */
    public EventIngestResponse retryPrediction(String eventId, TrustTracePrincipal principal) {
        IdentityEvent event = eventRepository.findByEventId(eventId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "EVENT_NOT_FOUND", "Event not found."));

        if (!principal.isAdmin() && !principal.publicId().equals(event.getAccountId())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "You cannot access another user's event.");
        }

        var existing = predictionRepository.findByEventId(event.getEventId());
        if (existing.isPresent()) {
            return persistenceHelper.buildIngestResponse(event.getEventId());
        }

        if (event.isSimulated()) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "SIMULATED_EVENT_RETRY_UNSUPPORTED",
                    "Simulated events must be re-submitted through the Simulation Lab."
            );
        }

        UserAccount targetUser = userAccountRepository.findByPublicId(event.getAccountId()).orElse(null);
        scorePersistedEvent(event, targetUser);
        return persistenceHelper.buildIngestResponse(event.getEventId());
    }

    @Transactional(readOnly = true)
    public PaginatedResponse<IdentityEventDto> searchEvents(
            TrustTracePrincipal principal,
            String search,
            String eventType,
            String riskStatus,
            String fromDate,
            String toDate,
            Boolean includeSimulated,
            String sortBy,
            String sortDir,
            int page,
            int pageSize
    ) {
        int safePage = Math.max(1, page);
        int safeSize = Math.min(100, Math.max(1, pageSize));
        String sortField = switch (sortBy != null ? sortBy : "timestamp") {
            case "eventType" -> "eventType";
            case "accountId" -> "accountId";
            default -> "eventTimestamp";
        };
        Sort.Direction direction = "asc".equalsIgnoreCase(sortDir) ? Sort.Direction.ASC : Sort.Direction.DESC;
        PageRequest pageable = PageRequest.of(safePage - 1, safeSize, Sort.by(direction, sortField));

        Specification<IdentityEvent> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (!principal.isAdmin()) {
                predicates.add(cb.equal(root.get("accountId"), principal.publicId()));
            }
            if (!Boolean.TRUE.equals(includeSimulated)) {
                predicates.add(cb.isFalse(root.get("simulated")));
            }
            if (eventType != null && !eventType.isBlank() && !"ALL".equalsIgnoreCase(eventType)) {
                predicates.add(cb.equal(root.get("eventType"), eventType.trim()));
            }
            if (fromDate != null && !fromDate.isBlank()) {
                Instant from = LocalDate.parse(fromDate.trim()).atStartOfDay().toInstant(ZoneOffset.UTC);
                predicates.add(cb.greaterThanOrEqualTo(root.get("eventTimestamp"), from));
            }
            if (toDate != null && !toDate.isBlank()) {
                Instant to = LocalDate.parse(toDate.trim()).plusDays(1).atStartOfDay().toInstant(ZoneOffset.UTC);
                predicates.add(cb.lessThan(root.get("eventTimestamp"), to));
            }
            if (search != null && !search.isBlank()) {
                String pattern = "%" + search.trim().toLowerCase() + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("eventId")), pattern),
                        cb.like(cb.lower(root.get("accountId")), pattern),
                        cb.like(cb.lower(cb.coalesce(root.get("location"), "")), pattern),
                        cb.like(cb.lower(cb.coalesce(root.get("ipAddress"), "")), pattern),
                        cb.like(cb.lower(cb.coalesce(root.get("deviceName"), "")), pattern)
                ));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };

        Page<IdentityEvent> eventPage = eventRepository.findAll(spec, pageable);
        List<Long> rowIds = eventPage.getContent().stream().map(IdentityEvent::getId).toList();
        Map<String, RiskPrediction> predByEventId = rowIds.isEmpty()
                ? Map.of()
                : predictionRepository.findByEventIds(rowIds).stream()
                        .collect(Collectors.toMap(RiskPrediction::getEventId, Function.identity()));

        List<IdentityEventDto> items = eventPage.getContent().stream()
                .map(evt -> {
                    RiskPrediction pred = predByEventId.containsKey(evt.getEventId())
                            ? predByEventId.get(evt.getEventId())
                            : predictionRepository.findByEventId(evt.getEventId()).orElse(null);
                    return mapper.toEventDto(evt, pred);
                })
                .filter(dto -> {
                    if (riskStatus == null || riskStatus.isBlank() || "ALL".equalsIgnoreCase(riskStatus)) {
                        return true;
                    }
                    return dto.riskStatus() != null && riskStatus.equalsIgnoreCase(dto.riskStatus().name());
                })
                .toList();

        return new PaginatedResponse<>(
                items,
                eventPage.getTotalElements(),
                safePage,
                safeSize,
                Math.max(1, eventPage.getTotalPages())
        );
    }

    @Transactional(readOnly = true)
    public IdentityEventDto getEventDetail(String eventId, TrustTracePrincipal principal) {
        IdentityEvent event = eventRepository.findByEventId(eventId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "EVENT_NOT_FOUND", "Event not found."));
        if (!principal.isAdmin() && !principal.publicId().equals(event.getAccountId())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "Access denied.");
        }
        RiskPrediction pred = predictionRepository.findByEventId(event.getEventId()).orElse(null);
        return mapper.toEventDto(event, pred);
    }

    @Transactional(readOnly = true)
    public List<ThreatAssessmentDto> listThreatAssessments(
            String accountId,
            TrustTracePrincipal principal
    ) {
        List<RiskPrediction> predictions;
        if (principal.isAdmin()) {
            predictions = (accountId != null && !accountId.isBlank())
                    ? predictionRepository.findByAccountIdOrderByPredictionTimestampDesc(accountId.trim())
                    : predictionRepository.findTop50ByOrderByPredictionTimestampDesc();
        } else {
            predictions = predictionRepository.findByAccountIdOrderByPredictionTimestampDesc(principal.publicId());
        }
        return predictions.stream().map(mapper::toThreatAssessmentDto).toList();
    }

    @Transactional(readOnly = true)
    public ThreatAssessmentDto getThreatAssessmentByEvent(String eventId, TrustTracePrincipal principal) {
        RiskPrediction prediction = predictionRepository.findByEventId(eventId)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND,
                        "PREDICTION_NOT_FOUND",
                        "No ML prediction recorded for this event."
                ));
        if (!principal.isAdmin() && !principal.publicId().equals(prediction.getAccountId())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "Access denied.");
        }
        return mapper.toThreatAssessmentDto(prediction);
    }

    private RiskPrediction scorePersistedEvent(IdentityEvent savedEvent, UserAccount targetUser) {
        return scorePersistedEvent(savedEvent, targetUser, null);
    }

    private RiskPrediction scorePersistedEvent(
            IdentityEvent savedEvent,
            UserAccount targetUser,
            Instant previousSuccessfulLoginAt
    ) {
        String activeModelVersion = mlEngineClient.checkHealth()
                .map(MlHealthResponse::identityModelVersion)
                .orElse(null);

        MlPredictRequest mlRequest = historicalFeatureService.buildLivePredictRequest(
                savedEvent,
                targetUser,
                activeModelVersion,
                previousSuccessfulLoginAt
        );

        try {
            MlPredictResponse mlResponse = mlEngineClient.predictIdentityEvent(mlRequest, savedEvent.getEventId());
            return persistenceHelper.persistPredictionResult(savedEvent.getId(), mlResponse);
        } catch (MlServiceUnavailableException ex) {
            persistenceHelper.markPredictionFailed(
                    savedEvent.getId(),
                    PredictionStatus.ML_UNAVAILABLE,
                    ex.getMessage()
            );
            throw ex;
        } catch (ApiException ex) {
            persistenceHelper.markPredictionFailed(
                    savedEvent.getId(),
                    PredictionStatus.FAILED,
                    ex.getMessage()
            );
            throw ex;
        }
    }

    private UserAccount resolveTargetUser(String requestedAccountId, TrustTracePrincipal principal) {
        if (principal.isAdmin() && requestedAccountId != null && !requestedAccountId.isBlank()) {
            return userAccountRepository.findByPublicId(requestedAccountId.trim())
                    .orElseGet(() -> userAccountRepository.findById(principal.id()).orElseThrow());
        }
        return userAccountRepository.findById(principal.id())
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "USER_NOT_FOUND", "User not found."));
    }

    private String resolveLoginEventId(String loginAttemptId) {
        String cleaned = nonBlank(loginAttemptId);
        if (cleaned != null) {
            String sanitized = cleaned.replaceAll("[^A-Za-z0-9_-]", "");
            if (!sanitized.isEmpty()) {
                return truncate("LGN-" + sanitized, 80);
            }
        }
        return "EVT-" + UUID.randomUUID().toString().substring(0, 10).toUpperCase();
    }

    private String deriveDeviceIdFromUserAgent(String userAgent) {
        String ua = nonBlank(userAgent);
        if (ua == null) {
            return null;
        }
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(ua.getBytes(StandardCharsets.UTF_8));
            return "UA-" + HexFormat.of().formatHex(digest).substring(0, 12).toUpperCase();
        } catch (NoSuchAlgorithmException ex) {
            return null;
        }
    }

    private String parseBrowserFromUserAgent(String userAgent) {
        String ua = nonBlank(userAgent);
        if (ua == null) return null;
        if (ua.contains("Edg/")) return "Edge";
        if (ua.contains("Chrome/") && !ua.contains("Edg/")) return "Chrome";
        if (ua.contains("Firefox/")) return "Firefox";
        if (ua.contains("Safari/") && !ua.contains("Chrome/")) return "Safari";
        return null;
    }

    private String parseOsFromUserAgent(String userAgent) {
        String ua = nonBlank(userAgent);
        if (ua == null) return null;
        if (ua.contains("Windows")) return "Windows";
        if (ua.contains("Mac OS X") || ua.contains("Macintosh")) return "macOS";
        if (ua.contains("Android")) return "Android";
        if (ua.contains("iPhone") || ua.contains("iPad")) return "iOS";
        if (ua.contains("Linux")) return "Linux";
        return null;
    }

    private String buildDeviceName(String browser, String os) {
        if (browser != null && os != null) return browser + " on " + os;
        if (browser != null) return browser;
        return os;
    }

    private boolean isLoopbackOrLocalIp(String ip) {
        if (ip == null) return true;
        return ip.equals("127.0.0.1") || ip.equals("::1") || ip.equals("0:0:0:0:0:0:0:1");
    }

    private String nonBlank(String val) {
        return (val != null && !val.isBlank()) ? val.trim() : null;
    }

    private String firstNonBlank(String primary, String fallback) {
        String p = nonBlank(primary);
        return p != null ? p : nonBlank(fallback);
    }

    private String truncate(String val, int maxLen) {
        if (val == null) return null;
        return val.length() <= maxLen ? val : val.substring(0, maxLen);
    }
}
