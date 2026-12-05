package com.trusttrace.backend.repository;

import com.trusttrace.backend.entity.RiskLevel;
import com.trusttrace.backend.entity.RiskPrediction;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RiskPredictionRepository extends JpaRepository<RiskPrediction, Long> {

    Optional<RiskPrediction> findByEventId(String eventId);

    @Query("""
        SELECT p FROM RiskPrediction p
        WHERE p.accountId = :accountId
          AND p.simulated = false
          AND p.modelVersion = :modelVersion
          AND p.event.eventTimestamp < :beforeTimestamp
        ORDER BY p.event.eventTimestamp ASC
    """)
    List<RiskPrediction> findPriorPredictionsByEventTimestamp(
            @Param("accountId") String accountId,
            @Param("modelVersion") String modelVersion,
            @Param("beforeTimestamp") Instant beforeTimestamp
    );

    List<RiskPrediction> findTop50ByOrderByPredictionTimestampDesc();

    List<RiskPrediction> findByAccountIdOrderByPredictionTimestampDesc(String accountId);

    List<RiskPrediction> findBySimulatedTrueOrderByPredictionTimestampDesc();

    long countBySimulatedFalseAndRiskLevel(RiskLevel riskLevel);

    long countBySimulatedFalseAndAccountThresholdCrossedTrue();

    @Query("SELECT AVG(p.accountRiskScore) FROM RiskPrediction p WHERE p.simulated = false")
    Double findAverageLiveAccountRiskScore();

    @Query("""
        SELECT p FROM RiskPrediction p
        WHERE p.simulated = false
          AND p.event.id IN :eventRowIds
    """)
    List<RiskPrediction> findByEventIds(@Param("eventRowIds") List<Long> eventRowIds);
}
