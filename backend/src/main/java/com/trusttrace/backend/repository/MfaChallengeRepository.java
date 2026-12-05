package com.trusttrace.backend.repository;

import com.trusttrace.backend.entity.MfaChallenge;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MfaChallengeRepository extends JpaRepository<MfaChallenge, Long> {
    Optional<MfaChallenge> findByChallengeId(String challengeId);
}
