package com.trusttrace.backend.controller;

import com.trusttrace.backend.dto.SecurityDtos.IncidentCompatDto;
import com.trusttrace.backend.dto.SecurityDtos.SecurityAlertDto;
import com.trusttrace.backend.dto.SecurityDtos.UpdateAlertRequest;
import com.trusttrace.backend.dto.SecurityDtos.UpdateIncidentStatusRequest;
import com.trusttrace.backend.entity.AlertStatus;
import com.trusttrace.backend.entity.RiskLevel;
import com.trusttrace.backend.security.TrustTracePrincipal;
import com.trusttrace.backend.service.AlertService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class AlertController {

    private final AlertService alertService;

    public AlertController(AlertService alertService) {
        this.alertService = alertService;
    }

    @GetMapping("/api/alerts")
    public ResponseEntity<List<SecurityAlertDto>> listAlerts(
            @AuthenticationPrincipal TrustTracePrincipal principal,
            @RequestParam(required = false) RiskLevel riskLevel,
            @RequestParam(required = false) AlertStatus status,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) Boolean simulated
    ) {
        return ResponseEntity.ok(alertService.listAlerts(principal, riskLevel, status, search, simulated));
    }

    @GetMapping({"/api/simulations/alerts", "/api/simulation/alerts"})
    public ResponseEntity<List<SecurityAlertDto>> listSimulationAlerts(
            @AuthenticationPrincipal TrustTracePrincipal principal
    ) {
        return ResponseEntity.ok(alertService.listSimulatedAlerts(principal));
    }

    @GetMapping("/api/alerts/{alertId}")
    public ResponseEntity<SecurityAlertDto> getAlert(
            @PathVariable String alertId,
            @AuthenticationPrincipal TrustTracePrincipal principal
    ) {
        return ResponseEntity.ok(alertService.getAlert(alertId, principal));
    }

    @PostMapping("/api/alerts/{alertId}/acknowledge")
    public ResponseEntity<SecurityAlertDto> acknowledgeAlert(
            @PathVariable String alertId,
            @AuthenticationPrincipal TrustTracePrincipal principal
    ) {
        return ResponseEntity.ok(alertService.acknowledgeAlert(alertId, principal));
    }

    @PatchMapping("/api/alerts/{alertId}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<SecurityAlertDto> updateAlert(
            @PathVariable String alertId,
            @RequestBody UpdateAlertRequest request,
            @AuthenticationPrincipal TrustTracePrincipal principal
    ) {
        return ResponseEntity.ok(alertService.updateAlert(alertId, request, principal));
    }

    @GetMapping("/api/incidents")
    public ResponseEntity<List<IncidentCompatDto>> listIncidents(
            @AuthenticationPrincipal TrustTracePrincipal principal,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String severity,
            @RequestParam(required = false) String search
    ) {
        return ResponseEntity.ok(alertService.listIncidents(principal, status, severity, search));
    }

    @GetMapping("/api/incidents/{incidentId}")
    public ResponseEntity<IncidentCompatDto> getIncidentDetail(
            @PathVariable String incidentId,
            @AuthenticationPrincipal TrustTracePrincipal principal
    ) {
        return ResponseEntity.ok(alertService.getIncidentDetail(incidentId, principal));
    }

    @PatchMapping("/api/incidents/{incidentId}/status")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<IncidentCompatDto> updateIncidentStatus(
            @PathVariable String incidentId,
            @Valid @RequestBody UpdateIncidentStatusRequest request,
            @AuthenticationPrincipal TrustTracePrincipal principal
    ) {
        return ResponseEntity.ok(
                alertService.updateIncidentStatus(incidentId, request.status(), request.notes(), principal)
        );
    }
}
