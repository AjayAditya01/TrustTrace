package com.trusttrace.backend.controller;

import com.trusttrace.backend.dto.SecurityDtos.BackendHealthDto;
import com.trusttrace.backend.ml.MlEngineClient;
import com.trusttrace.backend.ml.MlHealthResponse;
import java.time.Instant;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/system")
public class SystemController {

    private final MlEngineClient mlEngineClient;

    public SystemController(MlEngineClient mlEngineClient) {
        this.mlEngineClient = mlEngineClient;
    }

    @GetMapping("/health")
    public ResponseEntity<BackendHealthDto> health() {
        var mlHealth = mlEngineClient.checkHealth();
        boolean mlHealthy = mlHealth.map(h ->
                "healthy".equalsIgnoreCase(h.status())
                        && h.models() != null
                        && Boolean.TRUE.equals(h.models().get("identity_temporal_random_forest"))
        ).orElse(false);

        String version = mlHealth.map(MlHealthResponse::identityModelVersion).orElse(null);
        String msg = mlHealthy
                ? "Java Spring Boot and Python ML Engine are healthy."
                : "Java Spring Boot is running; Python ML Engine is unreachable.";

        return ResponseEntity.ok(new BackendHealthDto(
                true,
                mlHealthy,
                version,
                Instant.now().toString(),
                msg
        ));
    }
}
