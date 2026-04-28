package com.payguard.transaction.exception;

import java.util.UUID;

// RuntimeException (unchecked) — callers are not forced to catch it.
// Spring's @Transactional rolls back automatically on RuntimeException.
public class AccountNotFoundException extends RuntimeException {

    public AccountNotFoundException(UUID accountId) {
        super("Account not found: " + accountId);
    }
}
