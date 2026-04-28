package com.payguard.fraud.rules;

import com.payguard.common.event.TransactionCreatedEvent;
import org.springframework.stereotype.Component;

import java.util.Set;

/**
 * Flags transactions in currencies outside the eight most common globally-traded ones.
 * Low weight (20 pts) — a legitimate user might transact in an exotic currency,
 * but combined with high amount or velocity this is meaningful signal.
 */
@Component
public class UnusualCurrencyRule implements FraudRule {

    private static final Set<String> COMMON_CURRENCIES =
            Set.of("GBP", "USD", "EUR", "CHF", "JPY", "CAD", "AUD", "SGD");

    @Override
    public RuleResult evaluate(TransactionCreatedEvent event) {
        if (!COMMON_CURRENCIES.contains(event.currency())) {
            return RuleResult.trigger(20, "Unusual currency: " + event.currency());
        }
        return RuleResult.pass();
    }
}
