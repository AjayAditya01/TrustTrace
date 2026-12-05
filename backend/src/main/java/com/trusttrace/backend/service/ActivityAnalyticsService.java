package com.trusttrace.backend.service;

import com.trusttrace.backend.dto.SecurityDtos.ActivityAnalyticsDto;
import com.trusttrace.backend.dto.SecurityDtos.ActivityAnalyticsDto.DeviceActivityPoint;
import com.trusttrace.backend.dto.SecurityDtos.ActivityAnalyticsDto.EventDistributionPoint;
import com.trusttrace.backend.dto.SecurityDtos.ActivityAnalyticsDto.LoginActivityPoint;
import com.trusttrace.backend.dto.SecurityDtos.IdentityEventDto;
import com.trusttrace.backend.entity.IdentityEvent;
import com.trusttrace.backend.entity.RiskLevel;
import com.trusttrace.backend.entity.RiskPrediction;
import com.trusttrace.backend.repository.IdentityEventRepository;
import com.trusttrace.backend.repository.RiskPredictionRepository;
import com.trusttrace.backend.security.TrustTracePrincipal;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ActivityAnalyticsService {

    private static final DateTimeFormatter HOUR_FMT =
            DateTimeFormatter.ofPattern("HH:00").withZone(ZoneOffset.UTC);
    private static final DateTimeFormatter DAY_FMT =
            DateTimeFormatter.ofPattern("MMM dd").withZone(ZoneOffset.UTC);

    private final IdentityEventRepository eventRepository;
    private final RiskPredictionRepository predictionRepository;
    private final DtoMapperService mapper;

    public ActivityAnalyticsService(
            IdentityEventRepository eventRepository,
            RiskPredictionRepository predictionRepository,
            DtoMapperService mapper
    ) {
        this.eventRepository = eventRepository;
        this.predictionRepository = predictionRepository;
        this.mapper = mapper;
    }

    @Transactional(readOnly = true)
    public ActivityAnalyticsDto getAnalytics(String range, TrustTracePrincipal principal) {
        String safeRange = ("24h".equals(range) || "30d".equals(range)) ? range : "7d";
        Instant since = switch (safeRange) {
            case "24h" -> Instant.now().minus(24, ChronoUnit.HOURS);
            case "30d" -> Instant.now().minus(30, ChronoUnit.DAYS);
            default -> Instant.now().minus(7, ChronoUnit.DAYS);
        };
        DateTimeFormatter bucketFmt = "24h".equals(safeRange) ? HOUR_FMT : DAY_FMT;

        List<IdentityEvent> events = eventRepository.findLiveEventsSince(since).stream()
                .filter(e -> principal.isAdmin() || principal.publicId().equals(e.getAccountId()))
                .toList();

        List<Long> rowIds = events.stream().map(IdentityEvent::getId).toList();
        Map<String, RiskPrediction> predMap = rowIds.isEmpty()
                ? Map.of()
                : predictionRepository.findByEventIds(rowIds).stream()
                        .collect(Collectors.toMap(RiskPrediction::getEventId, p -> p, (a, b) -> a));

        Map<String, List<IdentityEvent>> loginBuckets = events.stream()
                .filter(e -> "login".equals(e.getEventType()))
                .collect(Collectors.groupingBy(
                        e -> bucketFmt.format(e.getEventTimestamp()),
                        LinkedHashMap::new,
                        Collectors.toList()
                ));

        List<LoginActivityPoint> loginActivity = loginBuckets.entrySet().stream()
                .map(entry -> {
                    long success = entry.getValue().stream()
                            .filter(e -> !Boolean.FALSE.equals(e.getLoginSuccessful()))
                            .count();
                    long failed = entry.getValue().stream()
                            .filter(e -> Boolean.FALSE.equals(e.getLoginSuccessful()))
                            .count();
                    return new LoginActivityPoint(entry.getKey(), success, failed);
                })
                .toList();

        Map<String, Long> distCounts = events.stream()
                .collect(Collectors.groupingBy(
                        IdentityEvent::getEventType,
                        LinkedHashMap::new,
                        Collectors.counting()
                ));
        List<EventDistributionPoint> distribution = distCounts.entrySet().stream()
                .map(e -> new EventDistributionPoint(e.getKey(), e.getValue()))
                .toList();

        Map<String, List<IdentityEvent>> byDevice = events.stream()
                .filter(e -> e.getDeviceName() != null && !e.getDeviceName().isBlank())
                .collect(Collectors.groupingBy(
                        IdentityEvent::getDeviceName,
                        LinkedHashMap::new,
                        Collectors.toList()
                ));
        List<DeviceActivityPoint> deviceActivity = byDevice.entrySet().stream()
                .map(entry -> {
                    List<IdentityEvent> devEvents = entry.getValue();
                    IdentityEvent latest = devEvents.get(devEvents.size() - 1);
                    long susp = devEvents.stream().filter(e -> {
                        RiskPrediction p = predMap.get(e.getEventId());
                        return p != null && (p.isAccountThresholdCrossed() || p.getRiskLevel() == RiskLevel.HIGH);
                    }).count();
                    String platform = latest.getOperatingSystem() != null ? latest.getOperatingSystem() : "Unknown";
                    return new DeviceActivityPoint(
                            entry.getKey(),
                            platform,
                            devEvents.size(),
                            susp,
                            latest.getDeviceTrustScore()
                    );
                })
                .toList();

        List<IdentityEventDto> timeline = events.stream()
                .sorted((a, b) -> b.getEventTimestamp().compareTo(a.getEventTimestamp()))
                .limit(40)
                .map(e -> mapper.toEventDto(e, predMap.get(e.getEventId())))
                .toList();

        return new ActivityAnalyticsDto(safeRange, loginActivity, distribution, deviceActivity, timeline);
    }
}
