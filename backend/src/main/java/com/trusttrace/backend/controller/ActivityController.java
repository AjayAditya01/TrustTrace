package com.trusttrace.backend.controller;

import com.trusttrace.backend.dto.SecurityDtos.ActivityAnalyticsDto;
import com.trusttrace.backend.security.TrustTracePrincipal;
import com.trusttrace.backend.service.ActivityAnalyticsService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/activity")
public class ActivityController {

    private final ActivityAnalyticsService analyticsService;

    public ActivityController(ActivityAnalyticsService analyticsService) {
        this.analyticsService = analyticsService;
    }

    @GetMapping("/analytics")
    public ResponseEntity<ActivityAnalyticsDto> getAnalytics(
            @RequestParam(defaultValue = "7d") String range,
            @AuthenticationPrincipal TrustTracePrincipal principal
    ) {
        return ResponseEntity.ok(analyticsService.getAnalytics(range, principal));
    }
}
