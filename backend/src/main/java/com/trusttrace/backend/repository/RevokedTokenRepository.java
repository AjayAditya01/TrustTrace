package com.trusttrace.backend.repository;

import com.trusttrace.backend.entity.RevokedToken;
import java.time.Instant;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RevokedTokenRepository extends JpaRepository<RevokedToken, Long> {
    boolean existsByTokenId(String tokenId);
    void deleteByExpiresAtBefore(Instant cutoff);
}
