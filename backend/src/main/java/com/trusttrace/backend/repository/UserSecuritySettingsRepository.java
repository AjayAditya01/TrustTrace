package com.trusttrace.backend.repository;

import com.trusttrace.backend.entity.UserSecuritySettings;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserSecuritySettingsRepository extends JpaRepository<UserSecuritySettings, Long> {
    Optional<UserSecuritySettings> findByUserAccountId(Long userId);
}
