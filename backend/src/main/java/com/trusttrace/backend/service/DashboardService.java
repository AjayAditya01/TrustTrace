package com.trusttrace.backend.service;

import com.trusttrace.backend.dto.SecurityDtos.ActivitySeriesPoint;
import com.trusttrace.backend.dto.SecurityDtos.DashboardSummaryDto;
import com.trusttrace.backend.dto.SecurityDtos.IdentityEventDto;
import com.trusttrace.backend.dto.SecurityDtos.SecurityAlertDto;
import com.trusttrace.backend.entity.AlertStatus;
import com.trusttrace.backend.entity.IdentityEvent;
import com.trusttrace.backend.entity.RiskLevel;
import com.trusttrace.backend.entity.RiskPrediction;
import com.trusttrace.backend.entity.SecurityAlert;
import com.trusttrace.backend.repository.IdentityEventRepository;
import com.trusttrace.backend.repository.RiskPredictionRepository;
import com.trusttrace.backend.repository.SecurityAlertRepository;
import com.trusttrace.backend.repository.UserAccountRepository;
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
public class DashboardService {

    private static final DateTimeFormatter DAY_FMT =
            DateTimeFormatter.ofPattern("MMM dd").withZone(ZoneOffset.UTC);

    private final UserAccountRepository userAccountRepository;
    private final IdentityEventRepository eventRepository;
    private final RiskPredictionRepository predictionRepository;
    private final SecurityAlertRepository alertRepository;
    private final DtoMapperService mapper;

    public DashboardService(
            UserAccountRepository userAccountRepository,
            IdentityEventRepository eventRepository,
            RiskPredictionRepository predictionRepository,
            SecurityAlertRepository alertRepository,
            DtoMapperService mapper
    ) {
        this.userAccountRepository = userAccountRepository;
        this.eventRepository = eventRepository;
        this.predictionRepository = predictionRepository;
        this.alertRepository = alertRepository;
        this.mapper = mapper;
    }

    @Transactional(readOnly = true)
    public DashboardSummaryDto getSummary(TrustTracePrincipal principal) {
        boolean isAdmin = principal.isAdmin();

        long totalUsers = isAdmin ? userAccountRepository.count() : 1L;
        List<IdentityEvent> liveEvents = eventRepository.findLiveEventsSince(Instant.EPOCH)
                .stream()
                .filter(e -> isAdmin || principal.publicId().equals(e.getAccountId()))
                .toList();

        List<RiskPrediction> livePredictions = liveEvents.stream()
                .map(e -> predictionRepository.findByEventId(e.getEventId()).orElse(null))
                .filter(p -> p != null)
                .toList();

        long totalEvents = liveEvents.size();
        long suspiciousEvents = livePredictions.stream()
                .filter(p -> p.isAccountThresholdCrossed() || p.getRiskLevel() == RiskLevel.HIGH)
                .count();

        List<SecurityAlert> alerts = isAdmin
                ? alertRepository.findBySimulatedFalseOrderByCreatedAtDesc()
                : alertRepository.findByAccountIdAndSimulatedFalseOrderByCreatedAtDesc(principal.publicId());
        long activeAlerts = alerts.stream()
                .filter(a -> a.getStatus() == AlertStatus.NEW || a.getStatus() == AlertStatus.INVESTIGATING)
                .count();

        Double meanScore = livePredictions.isEmpty()
                ? null
                : livePredictions.stream().mapToDouble(RiskPrediction::getAccountRiskScore).average().orElse(0.0);

        RiskLevel accountRiskStatus = RiskLevel.LOW;
        if (livePredictions.stream().anyMatch(p -> p.getRiskLevel() == RiskLevel.HIGH)) {
            accountRiskStatus = RiskLevel.HIGH;
        } else if (livePredictions.stream().anyMatch(p -> p.getRiskLevel() == RiskLevel.MEDIUM)) {
            accountRiskStatus = RiskLevel.MEDIUM;
        }

        Map<String, Long> riskDistribution = new LinkedHashMap<>();
        riskDistribution.put("LOW", livePredictions.stream().filter(p -> p.getRiskLevel() == RiskLevel.LOW).count());
        riskDistribution.put("MEDIUM", livePredictions.stream().filter(p -> p.getRiskLevel() == RiskLevel.MEDIUM).count());
        riskDistribution.put("HIGH", livePredictions.stream().filter(p -> p.getRiskLevel() == RiskLevel.HIGH).count());

        Instant fourteenDaysAgo = Instant.now().minus(14, ChronoUnit.DAYS);
        Map<String, List<IdentityEvent>> groupedByDay = liveEvents.stream()
                .filter(e -> !e.getEventTimestamp().isBefore(fourteenDaysAgo))
                .collect(Collectors.groupingBy(
                        e -> DAY_FMT.format(e.getEventTimestamp()),
                        LinkedHashMap::new,
                        Collectors.toList()
                ));

        Map<String, RiskPrediction> predMap = livePredictions.stream()
                .collect(Collectors.toMap(RiskPrediction::getEventId, p -> p, (a, b) -> a));

        List<ActivitySeriesPoint> activitySeries = groupedByDay.entrySet().stream()
                .map(entry -> {
                    long total = entry.getValue().size();
                    long susp = entry.getValue().stream()
                            .filter(e -> {
                                RiskPrediction p = predMap.get(e.getEventId());
                                return p != null && (p.isAccountThresholdCrossed() || p.getRiskLevel() == RiskLevel.HIGH);
                            })
                            .count();
                    long failed = entry.getValue().stream()
                            .filter(e -> "login".equals(e.getEventType()) && Boolean.FALSE.equals(e.getLoginSuccessful()))
                            .count();
                    return new ActivitySeriesPoint(entry.getKey(), total, susp, failed);
                })
                .toList();

        List<IdentityEventDto> recentEventDtos = liveEvents.stream()
                .sorted((a, b) -> b.getEventTimestamp().compareTo(a.getEventTimestamp()))
                .limit(8)
                .map(e -> mapper.toEventDto(e, predMap.get(e.getEventId())))
                .toList();

        List<SecurityAlertDto> recentAlertDtos = alerts.stream()
                .filter(a -> !a.isSimulated())
                .limit(6)
                .map(mapper::toAlertDto)
                .toList();

        String summaryHeadline = totalEvents == 0
                ? "No genuine identity events recorded yet"
                : String.format("%d identity events monitored · %d active alerts", totalEvents, activeAlerts);

        return new DashboardSummaryDto(
                summaryHeadline,
                Instant.now().toString(),
                totalUsers,
                totalEvents,
                suspiciousEvents,
                activeAlerts,
                accountRiskStatus,
                meanScore,
                riskDistribution,
                activitySeries,
                recentEventDtos,
                recentAlertDtos
        );
    }
}
