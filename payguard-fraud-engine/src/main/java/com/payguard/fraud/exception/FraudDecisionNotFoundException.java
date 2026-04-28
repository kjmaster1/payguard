package com.payguard.fraud.exception;

import java.util.UUID;

public class FraudDecisionNotFoundException extends RuntimeException {

    public FraudDecisionNotFoundException(UUID transactionId) {
        super("Fraud decision not found for transaction: " + transactionId);
    }
}
