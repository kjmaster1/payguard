package com.payguard.transaction.dto;

import java.time.Instant;
import java.util.List;

public record ErrorResponse(
        String message,
        List<String> errors,
        Instant timestamp
) {
    // Convenience factory for a single-message error (e.g. 404 Not Found).
    public static ErrorResponse of(String message) {
        return new ErrorResponse(message, List.of(), Instant.now());
    }

    // Convenience factory for validation errors (e.g. 400 Bad Request with field details).
    public static ErrorResponse ofErrors(String message, List<String> errors) {
        return new ErrorResponse(message, errors, Instant.now());
    }
}
