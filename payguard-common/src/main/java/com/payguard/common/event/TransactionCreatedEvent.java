package com.payguard.common.event;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Published by Transaction Service → consumed by Fraud Engine.
 *
 * Using a Java 21 Record gives us:
 *   - Immutability by default (all fields are final)
 *   - Auto-generated equals/hashCode/toString
 *   - Compact syntax with no boilerplate
 *
 * Jackson can serialise Records out of the box since Jackson 2.12.
 * The Kafka topic is "transactions.created".
 */
public record TransactionCreatedEvent(
        UUID transactionId,
        UUID senderId,
        UUID receiverId,
        BigDecimal amount,
        String currency,
        String senderIpAddress,
        Double senderLatitude,
        Double senderLongitude,
        Instant occurredAt
) {}
