package com.trusttrace.backend.controller;

import com.trusttrace.backend.dto.SecurityDtos.TrustedDeviceDto;
import com.trusttrace.backend.dto.SecurityDtos.UpdateDeviceTrustRequest;
import com.trusttrace.backend.security.TrustTracePrincipal;
import com.trusttrace.backend.service.DeviceService;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/devices")
public class DeviceController {

    private final DeviceService deviceService;

    public DeviceController(DeviceService deviceService) {
        this.deviceService = deviceService;
    }

    @GetMapping
    public ResponseEntity<List<TrustedDeviceDto>> listDevices(
            @AuthenticationPrincipal TrustTracePrincipal principal
    ) {
        return ResponseEntity.ok(deviceService.listDevices(principal));
    }

    @PatchMapping("/{deviceId}/trust")
    public ResponseEntity<TrustedDeviceDto> updateTrust(
            @PathVariable String deviceId,
            @RequestBody UpdateDeviceTrustRequest request,
            @AuthenticationPrincipal TrustTracePrincipal principal
    ) {
        return ResponseEntity.ok(deviceService.updateTrust(deviceId, request.trusted(), principal));
    }

    @DeleteMapping("/{deviceId}")
    public ResponseEntity<Void> revokeDevice(
            @PathVariable String deviceId,
            @AuthenticationPrincipal TrustTracePrincipal principal
    ) {
        deviceService.revokeDevice(deviceId, principal);
        return ResponseEntity.noContent().build();
    }
}
