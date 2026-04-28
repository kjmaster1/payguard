package com.payguard.fraud.rules;

/**
 * Immutable value object returned by every FraudRule.
 * Using a Record gives us equals/hashCode/toString and final fields for free.
 *
 * triggered  — whether this rule fired
 * riskScore  — how many risk points this rule contributes (0 if not triggered)
 * reason     — human-readable explanation for audit logs (null if not triggered)
 */
public record RuleResult(boolean triggered, int riskScore, String reason) {

    public static RuleResult pass() {
        return new RuleResult(false, 0, null);
    }

    public static RuleResult trigger(int riskScore, String reason) {
        return new RuleResult(true, riskScore, reason);
    }
}
