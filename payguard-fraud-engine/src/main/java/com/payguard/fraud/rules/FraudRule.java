package com.payguard.fraud.rules;

import com.payguard.common.event.TransactionCreatedEvent;

/**
 * Strategy interface. Each fraud rule is a separate @Component that implements this.
 * The RuleEngine holds a List<FraudRule> — Spring injects all implementations automatically.
 * To add a new rule: create a class, implement this interface, annotate with @Component.
 * Nothing else needs to change (Open/Closed Principle).
 */
public interface FraudRule {
    RuleResult evaluate(TransactionCreatedEvent event);
}
