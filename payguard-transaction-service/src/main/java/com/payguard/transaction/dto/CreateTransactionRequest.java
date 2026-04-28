package com.payguard.transaction.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.UUID;

// A Record is ideal here: it is immutable, concise, and carries no behaviour.
// Validation annotations on record components work identically to fields on a class.
// Spring activates these when the controller method is annotated with @Valid.
public record CreateTransactionRequest(

        @NotNull(message = "Sender ID is required")
        UUID senderId,

        @NotNull(message = "Receiver ID is required")
        UUID receiverId,

        // @Positive ensures amount > 0. @NotNull is also needed because
        // @Positive does not reject null — it simply skips null values.
        @NotNull(message = "Amount is required")
        @Positive(message = "Amount must be greater than zero")
        BigDecimal amount,

        // ISO 4217 currency codes are always exactly 3 characters.
        @NotBlank(message = "Currency is required")
        @Size(min = 3, max = 3, message = "Currency must be a 3-character ISO 4217 code")
        String currency,

        @NotBlank(message = "Sender IP address is required")
        String senderIpAddress,

        // Geolocation is optional — not all clients can provide it.
        Double senderLatitude,
        Double senderLongitude
) {}
