package com.payguard.fraud.rules;

import com.payguard.common.event.TransactionCreatedEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Orchestrates all fraud rules without knowing which rules exist.
 *
 * Spring collects every bean implementing FraudRule and injects them as a List.
 * The engine is completely decoupled from the individual rule classes —
 * it doesn't import HighAmountRule, VelocityRule, or any other concrete type.
 */
@Component
@RequiredArgsConstructor
public class RuleEngine {

    private final List<FraudRule> rules;

    public List<RuleResult> evaluate(TransactionCreatedEvent event) {
        return rules.stream()
                .map(rule -> rule.evaluate(event))
                .toList();
    }
}
