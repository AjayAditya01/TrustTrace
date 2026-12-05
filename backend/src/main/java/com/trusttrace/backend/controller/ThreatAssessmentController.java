package com.trusttrace.backend.controller;

import com.trusttrace.backend.dto.SecurityDtos.ThreatAssessmentDto;
import com.trusttrace.backend.security.TrustTracePrincipal;
import com.trusttrace.backend.service.IdentityEventService;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class ThreatAssessmentController {

    private final IdentityEventService eventService;

    public ThreatAssessmentController(IdentityEventService eventService) {
        this.eventService = eventService;
    }

    @GetMapping({"/api/threats/assessments", "/api/predictions"})
    public ResponseEntity<List<ThreatAssessmentDto>> listAssessments(
            @RequestParam(required = false) String accountId,
            @AuthenticationPrincipal TrustTracePrincipal principal
    ) {
        return ResponseEntity.ok(eventService.listThreatAssessments(accountId, principal));
    }

    @GetMapping({"/api/threats/events/{eventId}", "/api/predictions/events/{eventId}"})
    public ResponseEntity<ThreatAssessmentDto> getByEvent(
            @PathVariable String eventId,
            @AuthenticationPrincipal TrustTracePrincipal principal
    ) {
        return ResponseEntity.ok(eventService.getThreatAssessmentByEvent(eventId, principal));
    }
}
