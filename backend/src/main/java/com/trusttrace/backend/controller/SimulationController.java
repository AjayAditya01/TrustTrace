package com.trusttrace.backend.controller;

import com.trusttrace.backend.dto.SecurityDtos.SimulationHistoryItemDto;
import com.trusttrace.backend.dto.SecurityDtos.SimulationRequestDto;
import com.trusttrace.backend.dto.SecurityDtos.ThreatAssessmentDto;
import com.trusttrace.backend.security.TrustTracePrincipal;
import com.trusttrace.backend.service.SimulationService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class SimulationController {

    private final SimulationService simulationService;

    public SimulationController(SimulationService simulationService) {
        this.simulationService = simulationService;
    }

    @PostMapping({"/api/simulations/run", "/api/simulation/run"})
    public ResponseEntity<ThreatAssessmentDto> runSimulation(
            @Valid @RequestBody SimulationRequestDto request,
            @AuthenticationPrincipal TrustTracePrincipal principal
    ) {
        return ResponseEntity.ok(simulationService.runSimulation(request, principal));
    }

    @GetMapping({"/api/simulations/history", "/api/simulation/history"})
    public ResponseEntity<List<SimulationHistoryItemDto>> getHistory(
            @AuthenticationPrincipal TrustTracePrincipal principal
    ) {
        return ResponseEntity.ok(simulationService.getSimulationHistory(principal));
    }
}
