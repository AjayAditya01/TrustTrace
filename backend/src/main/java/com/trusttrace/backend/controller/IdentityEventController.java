package com.trusttrace.backend.controller;

import com.trusttrace.backend.dto.SecurityDtos.EventIngestResponse;
import com.trusttrace.backend.dto.SecurityDtos.IdentityEventDto;
import com.trusttrace.backend.dto.SecurityDtos.IngestEventRequest;
import com.trusttrace.backend.dto.SecurityDtos.PaginatedResponse;
import com.trusttrace.backend.security.TrustTracePrincipal;
import com.trusttrace.backend.service.IdentityEventService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class IdentityEventController {

    private final IdentityEventService eventService;

    public IdentityEventController(IdentityEventService eventService) {
        this.eventService = eventService;
    }

    @PostMapping({"/api/events", "/api/identity/events"})
    public ResponseEntity<EventIngestResponse> ingestEvent(
            @Valid @RequestBody IngestEventRequest request,
            @AuthenticationPrincipal TrustTracePrincipal principal
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(eventService.ingestLiveEvent(request, principal));
    }

    @PostMapping({"/api/events/{eventId}/retry-prediction", "/api/identity/events/{eventId}/retry-prediction"})
    public ResponseEntity<EventIngestResponse> retryPrediction(
            @PathVariable String eventId,
            @AuthenticationPrincipal TrustTracePrincipal principal
    ) {
        return ResponseEntity.ok(eventService.retryPrediction(eventId, principal));
    }

    @GetMapping({"/api/identity/events", "/api/events"})
    public ResponseEntity<PaginatedResponse<IdentityEventDto>> searchEvents(
            @AuthenticationPrincipal TrustTracePrincipal principal,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String eventType,
            @RequestParam(required = false) String riskStatus,
            @RequestParam(required = false) String fromDate,
            @RequestParam(required = false) String toDate,
            @RequestParam(required = false) Boolean includeSimulated,
            @RequestParam(defaultValue = "timestamp") String sortBy,
            @RequestParam(defaultValue = "desc") String sortDir,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "15") int pageSize
    ) {
        return ResponseEntity.ok(eventService.searchEvents(
                principal, search, eventType, riskStatus, fromDate, toDate,
                includeSimulated, sortBy, sortDir, page, pageSize
        ));
    }

    @GetMapping({"/api/identity/events/{eventId}", "/api/events/{eventId}"})
    public ResponseEntity<IdentityEventDto> getEventDetail(
            @PathVariable String eventId,
            @AuthenticationPrincipal TrustTracePrincipal principal
    ) {
        return ResponseEntity.ok(eventService.getEventDetail(eventId, principal));
    }
}
