package com.trusttrace.backend.repository;

import com.trusttrace.backend.entity.TrackedDevice;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TrackedDeviceRepository extends JpaRepository<TrackedDevice, Long> {
    Optional<TrackedDevice> findByDeviceIdAndAccountId(String deviceId, String accountId);
    Optional<TrackedDevice> findFirstByDeviceId(String deviceId);
    List<TrackedDevice> findByAccountIdOrderByLastSeenAtDesc(String accountId);
    List<TrackedDevice> findAllByOrderByLastSeenAtDesc();
}
