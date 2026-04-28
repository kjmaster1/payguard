package com.payguard.notification.repository;

import com.payguard.common.enums.FraudDecision;
import com.payguard.notification.domain.Alert;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface AlertRepository extends JpaRepository<Alert, UUID> {

    Optional<Alert> findByTransactionId(UUID transactionId);

    // Spring Data derives: WHERE decision = ? — lets the REST API filter by APPROVED/REVIEW/BLOCKED
    Page<Alert> findByDecision(FraudDecision decision, Pageable pageable);

    // Filter unacknowledged alerts — the operations team's primary work queue
    Page<Alert> findByAcknowledged(boolean acknowledged, Pageable pageable);

    // Combine both filters: e.g. unacknowledged BLOCKED alerts
    Page<Alert> findByDecisionAndAcknowledged(FraudDecision decision, boolean acknowledged, Pageable pageable);
}
