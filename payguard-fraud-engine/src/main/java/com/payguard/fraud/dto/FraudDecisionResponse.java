package com.payguard.fraud.dto;

import com.payguard.common.enums.FraudDecision;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record FraudDecisionResponse(
        UUID id,
        UUID transactionId,
        UUID senderId,
        BigDecimal amount,
        String currency,
        FraudDecision decision,
        int riskScore,
        String reason,
        Instant decidedAt
) {}
