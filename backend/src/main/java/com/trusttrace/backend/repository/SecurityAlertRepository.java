package com.trusttrace.backend.repository;

import com.trusttrace.backend.entity.AlertStatus;
import com.trusttrace.backend.entity.RiskLevel;
import com.trusttrace.backend.entity.SecurityAlert;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SecurityAlertRepository extends JpaRepository<SecurityAlert, Long> {

    Optional<SecurityAlert> findByAlertId(String alertId);

    List<SecurityAlert> findByOrderByCreatedAtDesc();

    List<SecurityAlert> findBySimulatedFalseOrderByCreatedAtDesc();

    List<SecurityAlert> findByAccountIdOrderByCreatedAtDesc(String accountId);

    List<SecurityAlert> findByAccountIdAndSimulatedFalseOrderByCreatedAtDesc(String accountId);

    List<SecurityAlert> findByAccountIdOrUserAccount_IdOrderByCreatedAtDesc(String accountId, Long userId);

    List<SecurityAlert> findBySimulatedTrueAndUserAccount_IdOrderByCreatedAtDesc(Long userId);

    List<SecurityAlert> findByRiskLevelOrderByCreatedAtDesc(RiskLevel riskLevel);

    List<SecurityAlert> findByStatusOrderByCreatedAtDesc(AlertStatus status);

    List<SecurityAlert> findByRiskLevelAndStatusOrderByCreatedAtDesc(RiskLevel riskLevel, AlertStatus status);

    long countBySimulatedFalseAndStatusIn(Collection<AlertStatus> statuses);

    Optional<SecurityAlert> findByEvent_Id(Long eventRowId);

    Optional<SecurityAlert> findFirstByAccountIdAndSimulatedFalseAndStatusNotInOrderByCreatedAtDesc(
            String accountId,
            Collection<AlertStatus> resolvedStatuses
    );

    Optional<SecurityAlert> findFirstByAccountIdAndSimulatedTrueAndUserAccount_IdAndStatusNotInOrderByCreatedAtDesc(
            String accountId,
            Long userId,
            Collection<AlertStatus> resolvedStatuses
    );

    Optional<SecurityAlert> findFirstByAccountIdAndSimulatedTrueAndStatusNotInOrderByCreatedAtDesc(
            String accountId,
            Collection<AlertStatus> resolvedStatuses
    );
}
