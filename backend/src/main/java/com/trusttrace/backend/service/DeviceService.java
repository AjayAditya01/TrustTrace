package com.trusttrace.backend.service;

import com.trusttrace.backend.dto.SecurityDtos.TrustedDeviceDto;
import com.trusttrace.backend.entity.IdentityEvent;
import com.trusttrace.backend.entity.TrackedDevice;
import com.trusttrace.backend.exception.ApiException;
import com.trusttrace.backend.repository.TrackedDeviceRepository;
import com.trusttrace.backend.security.TrustTracePrincipal;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DeviceService {

    private final TrackedDeviceRepository deviceRepository;
    private final DtoMapperService mapper;

    public DeviceService(TrackedDeviceRepository deviceRepository, DtoMapperService mapper) {
        this.deviceRepository = deviceRepository;
        this.mapper = mapper;
    }

    @Transactional
    public void recordDeviceObservation(IdentityEvent event) {
        if (event.isSimulated()) {
            return;
        }
        String devId = event.getDeviceId();
        if (devId == null || devId.isBlank()) {
            return;
        }

        TrackedDevice device = deviceRepository
                .findByDeviceIdAndAccountId(devId, event.getAccountId())
                .orElseGet(() -> {
                    TrackedDevice created = new TrackedDevice();
                    created.setDeviceId(devId);
                    created.setAccountId(event.getAccountId());
                    created.setUserAccount(event.getUserAccount());
                    created.setFirstSeenAt(event.getEventTimestamp());
                    created.setTrusted(!event.isNewDevice() && event.getDeviceTrustScore() >= 0.70);
                    return created;
                });

        device.setDeviceName(
                event.getDeviceName() != null && !event.getDeviceName().isBlank()
                        ? event.getDeviceName()
                        : devId
        );
        device.setBrowser(event.getBrowser());
        device.setOperatingSystem(event.getOperatingSystem());
        device.setLocation(event.getLocation());
        double observedTrust = device.isTrusted()
                ? event.getDeviceTrustScore()
                : Math.min(event.getDeviceTrustScore(), 0.45);
        device.setTrustScore(observedTrust);
        device.setLastSeenAt(event.getEventTimestamp());
        if (device.getUserAccount() == null && event.getUserAccount() != null) {
            device.setUserAccount(event.getUserAccount());
        }
        deviceRepository.save(device);
    }

    @Transactional(readOnly = true)
    public List<TrustedDeviceDto> listDevices(TrustTracePrincipal principal) {
        List<TrackedDevice> devices = principal.isAdmin()
                ? deviceRepository.findAllByOrderByLastSeenAtDesc()
                : deviceRepository.findByAccountIdOrderByLastSeenAtDesc(principal.publicId());
        return devices.stream().map(d -> mapper.toDeviceDto(d, null)).toList();
    }

    @Transactional
    public TrustedDeviceDto updateTrust(String deviceId, boolean trusted, TrustTracePrincipal principal) {
        TrackedDevice device = findAuthorizedDevice(deviceId, principal);
        device.setTrusted(trusted);
        device.setTrustScore(trusted
                ? Math.max(device.getTrustScore(), 0.85)
                : Math.min(device.getTrustScore(), 0.45));
        return mapper.toDeviceDto(deviceRepository.save(device), null);
    }

    @Transactional
    public void revokeDevice(String deviceId, TrustTracePrincipal principal) {
        TrackedDevice device = findAuthorizedDevice(deviceId, principal);
        deviceRepository.delete(device);
    }

    private TrackedDevice findAuthorizedDevice(String deviceId, TrustTracePrincipal principal) {
        TrackedDevice device = principal.isAdmin()
                ? deviceRepository.findFirstByDeviceId(deviceId)
                        .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "DEVICE_NOT_FOUND", "Device not found."))
                : deviceRepository.findByDeviceIdAndAccountId(deviceId, principal.publicId())
                        .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "DEVICE_NOT_FOUND", "Device not found."));
        return device;
    }
}
