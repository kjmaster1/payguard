package com.payguard.common.event;

import com.payguard.common.enums.FraudDecision;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Published by Fraud Engine → consumed by Transaction Service (status update)
 * and Notification Service (alert creation).
 *
 * Fan-out pattern: one producer, two independent consumers.
 * Both consumer groups progress at their own pace with no coupling.
 *
 * Events should be self-contained. Including senderId, amount, and currency
 * means downstream consumers never need to call another service to build their
 * own records — they are fully autonomous from the event alone.
 *
 * The Kafka topic is "fraud.decisions".
 */
public record FraudDecisionEvent(
        UUID transactionId,
        UUID senderId,
        BigDecimal amount,
        String currency,
        FraudDecision decision,
        int riskScore,
        String reason,
        Instant decidedAt
) {}
