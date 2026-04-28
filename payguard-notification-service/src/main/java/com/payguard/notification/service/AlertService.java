package com.payguard.notification.service;

import com.payguard.common.enums.FraudDecision;
import com.payguard.common.event.FraudDecisionEvent;
import com.payguard.notification.domain.Alert;
import com.payguard.notification.exception.AlertNotFoundException;
import com.payguard.notification.repository.AlertRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class AlertService {

    private final AlertRepository alertRepository;

    /**
     * Called by the Kafka consumer (not the consumer method itself, which must
     * not be @Transactional — see FraudDecisionConsumer for the explanation).
     *
     * Idempotency: the UNIQUE constraint on transaction_id is the hard guarantee;
     * this check is the fast path that avoids a constraint violation exception
     * on re-delivery.
     */
    @Transactional
    public void createAlert(FraudDecisionEvent event) {
        if (alertRepository.findByTransactionId(event.transactionId()).isPresent()) {
            log.warn("Alert already exists for transaction={} — skipping duplicate", event.transactionId());
            return;
        }

        Alert alert = Alert.builder()
                .id(UUID.randomUUID())
                .transactionId(event.transactionId())
                .senderId(event.senderId())
                .amount(event.amount())
                .currency(event.currency())
                .decision(event.decision())
                .riskScore(event.riskScore())
                .reason(event.reason())
                .build();

        alertRepository.save(alert);
        log.info("Alert created transaction={} decision={}", event.transactionId(), event.decision());
    }

    @Transactional(readOnly = true)
    public Alert getById(UUID id) {
        return alertRepository.findById(id)
                .orElseThrow(() -> new AlertNotFoundException(id));
    }

    /**
     * Flexible query: any combination of decision filter and acknowledged filter.
     * Null parameters mean "no filter on that dimension".
     */
    @Transactional(readOnly = true)
    public Page<Alert> getAlerts(FraudDecision decision, Boolean acknowledged, Pageable pageable) {
        if (decision != null && acknowledged != null) {
            return alertRepository.findByDecisionAndAcknowledged(decision, acknowledged, pageable);
        }
        if (decision != null) {
            return alertRepository.findByDecision(decision, pageable);
        }
        if (acknowledged != null) {
            return alertRepository.findByAcknowledged(acknowledged, pageable);
        }
        return alertRepository.findAll(pageable);
    }

    @Transactional
    public Alert acknowledge(UUID id) {
        Alert alert = alertRepository.findById(id)
                .orElseThrow(() -> new AlertNotFoundException(id));
        alert.setAcknowledged(true);
        // No explicit save() — Hibernate dirty-checking flushes the UPDATE at commit.
        log.info("Alert acknowledged id={} transaction={}", id, alert.getTransactionId());
        return alert;
    }
}
