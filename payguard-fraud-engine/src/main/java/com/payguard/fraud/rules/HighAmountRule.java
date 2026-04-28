package com.payguard.fraud.rules;

import com.payguard.common.event.TransactionCreatedEvent;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

/**
 * Triggers when a single transaction exceeds £5,000.
 * Contributes 30 risk points — not enough alone to block, but combined with
 * other rules (e.g. unusual currency) it pushes the score into REVIEW territory.
 */
@Component
public class HighAmountRule implements FraudRule {

    private static final BigDecimal THRESHOLD = new BigDecimal("5000.00");

    @Override
    public RuleResult evaluate(TransactionCreatedEvent event) {
        if (event.amount().compareTo(THRESHOLD) > 0) {
            return RuleResult.trigger(30,
                    "Amount " + event.amount() + " " + event.currency() + " exceeds threshold " + THRESHOLD);
        }
        return RuleResult.pass();
    }
}
