package com.trusttrace.backend.repository;

import com.trusttrace.backend.entity.IdentityEvent;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface IdentityEventRepository
        extends JpaRepository<IdentityEvent, Long>, JpaSpecificationExecutor<IdentityEvent> {

    Optional<IdentityEvent> findByEventId(String eventId);

    List<IdentityEvent> findByAccountIdAndSimulatedFalseAndEventTimestampBeforeOrderByEventTimestampAsc(
            String accountId,
            Instant beforeTimestamp
    );

    List<IdentityEvent> findByAccountIdOrderByEventTimestampDesc(String accountId);

    List<IdentityEvent> findTop10BySimulatedFalseOrderByEventTimestampDesc();

    List<IdentityEvent> findBySimulatedTrueOrderByEventTimestampDesc();

    Page<IdentityEvent> findByAccountId(String accountId, Pageable pageable);

    @Query("""
        SELECT e FROM IdentityEvent e
        WHERE e.simulated = false
          AND e.eventTimestamp >= :since
        ORDER BY e.eventTimestamp ASC
    """)
    List<IdentityEvent> findLiveEventsSince(@Param("since") Instant since);

    @Query("""
        SELECT e FROM IdentityEvent e
        WHERE e.accountId = :accountId
          AND e.simulated = false
          AND e.eventType = 'login'
          AND e.loginSuccessful = true
          AND e.eventTimestamp < :beforeTimestamp
        ORDER BY e.eventTimestamp DESC
    """)
    List<IdentityEvent> findPreviousSuccessfulLogins(
            @Param("accountId") String accountId,
            @Param("beforeTimestamp") Instant beforeTimestamp
    );

    @Query("""
        SELECT COUNT(e) FROM IdentityEvent e
        WHERE e.accountId = :accountId
          AND e.simulated = false
          AND e.eventType = 'login'
          AND e.loginSuccessful = false
          AND e.mfaFailure = false
          AND e.eventTimestamp >= :windowStart
          AND e.eventTimestamp < :windowEnd
    """)
    long countFailedLoginsInWindow(
            @Param("accountId") String accountId,
            @Param("windowStart") Instant windowStart,
            @Param("windowEnd") Instant windowEnd
    );

    @Query("""
        SELECT COALESCE(SUM(CASE WHEN e.failedLoginAttempts > 0 THEN e.failedLoginAttempts ELSE 1 END), 0L)
        FROM IdentityEvent e
        WHERE e.accountId = :accountId
          AND e.simulated = false
          AND e.eventType = 'login'
          AND e.loginSuccessful = false
          AND e.mfaFailure = false
          AND e.eventTimestamp >= :windowStart
          AND e.eventTimestamp < :windowEnd
    """)
    long sumFailedLoginAttemptsInWindow(
            @Param("accountId") String accountId,
            @Param("windowStart") Instant windowStart,
            @Param("windowEnd") Instant windowEnd
    );

    @Query("""
        SELECT COUNT(e) FROM IdentityEvent e
        WHERE e.accountId = :accountId
          AND e.simulated = false
          AND e.mfaSuccess = false
          AND e.loginSuccessful = false
          AND e.mfaFailure = true
          AND e.eventTimestamp >= :windowStart
          AND e.eventTimestamp < :windowEnd
    """)
    long countFailedMfaAttemptsInWindow(
            @Param("accountId") String accountId,
            @Param("windowStart") Instant windowStart,
            @Param("windowEnd") Instant windowEnd
    );

    long countBySimulatedFalse();
}
