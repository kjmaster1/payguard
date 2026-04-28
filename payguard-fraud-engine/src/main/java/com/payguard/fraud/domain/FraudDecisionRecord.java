package com.payguard.fraud.domain;

import com.payguard.common.enums.FraudDecision;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

// "Record" is a reserved word in Java 16+, so we name this FraudDecisionRecord.
@Entity
@Table(name = "fraud_decisions")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FraudDecisionRecord {

    @Id
    private UUID id;

    // UNIQUE constraint enforces idempotency — duplicate events cannot insert twice.
    @Column(name = "transaction_id", nullable = false, unique = true)
    private UUID transactionId;

    @Column(name = "sender_id", nullable = false)
    private UUID senderId;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal amount;

    @Column(nullable = false, length = 3)
    private String currency;

    // STRING means we store "APPROVED", not 0. Safe against enum reordering.
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private FraudDecision decision;

    @Column(name = "risk_score", nullable = false)
    private int riskScore;

    // Concatenated reasons from all triggered rules, nullable when no rules fire.
    @Column(length = 500)
    private String reason;

    @CreationTimestamp
    @Column(name = "decided_at", nullable = false, updatable = false)
    private Instant decidedAt;
}
