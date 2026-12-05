package com.trusttrace.backend.controller;

import com.trusttrace.backend.dto.SecurityDtos.SecuritySettingsDto;
import com.trusttrace.backend.dto.SecurityDtos.UpdateSecuritySettingsRequest;
import com.trusttrace.backend.security.TrustTracePrincipal;
import com.trusttrace.backend.service.SettingsService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/settings")
public class SettingsController {

    private final SettingsService settingsService;

    public SettingsController(SettingsService settingsService) {
        this.settingsService = settingsService;
    }

    @GetMapping
    public ResponseEntity<SecuritySettingsDto> getSettings(
            @AuthenticationPrincipal TrustTracePrincipal principal
    ) {
        return ResponseEntity.ok(settingsService.getSettings(principal));
    }

    @PutMapping
    public ResponseEntity<SecuritySettingsDto> updateSettings(
            @RequestBody UpdateSecuritySettingsRequest request,
            @AuthenticationPrincipal TrustTracePrincipal principal
    ) {
        return ResponseEntity.ok(settingsService.updateSettings(request, principal));
    }
}
