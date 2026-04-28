package com.payguard.transaction.exception;

import com.payguard.transaction.dto.ErrorResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.List;

// @RestControllerAdvice intercepts exceptions from every @RestController in this service.
// It prevents raw stack traces leaking to clients and ensures consistent error shapes.
@RestControllerAdvice
@Slf4j
public class GlobalExceptionHandler {

    // Triggered when the sender or receiver account UUID doesn't exist in the DB.
    @ExceptionHandler(AccountNotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public ErrorResponse handleAccountNotFound(AccountNotFoundException ex) {
        log.warn("Account not found: {}", ex.getMessage());
        return ErrorResponse.of(ex.getMessage());
    }

    @ExceptionHandler(TransactionNotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public ErrorResponse handleTransactionNotFound(TransactionNotFoundException ex) {
        log.warn("Transaction not found: {}", ex.getMessage());
        return ErrorResponse.of(ex.getMessage());
    }

    // Triggered when @Valid fails on a @RequestBody — e.g. missing senderId,
    // non-positive amount, wrong currency length.
    @ExceptionHandler(MethodArgumentNotValidException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorResponse handleValidationErrors(MethodArgumentNotValidException ex) {
        // Collect every field-level violation into a readable list.
        // e.g. ["amount: Amount must be greater than zero", "currency: must be a 3-character ISO 4217 code"]
        List<String> errors = ex.getBindingResult().getFieldErrors()
                .stream()
                .map(FieldError::getDefaultMessage)
                .toList();

        return ErrorResponse.ofErrors("Validation failed", errors);
    }

    // Catch-all: prevents internal details leaking on unexpected errors.
    @ExceptionHandler(Exception.class)
    @ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
    public ErrorResponse handleUnexpected(Exception ex) {
        log.error("Unexpected error", ex);
        return ErrorResponse.of("An unexpected error occurred");
    }
}
