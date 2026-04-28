package com.payguard.transaction.dto;

import com.payguard.common.enums.TransactionStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

// The outbound contract. Only exposes what the client needs to know.
// The internal sender Account entity (with its balance, etc.) is never exposed.
// senderId is a flat UUID here — no nested Account object in the response.
public record TransactionResponse(
        UUID id,
        UUID senderId,
        UUID receiverId,
        BigDecimal amount,
        String currency,
        TransactionStatus status,
        String senderIpAddress,
        Instant createdAt
) {}
