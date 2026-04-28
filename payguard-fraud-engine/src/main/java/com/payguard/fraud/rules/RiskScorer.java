package com.payguard.fraud.rules;

import com.payguard.common.enums.FraudDecision;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Converts a list of RuleResults into a final FraudDecision.
 *
 * Thresholds (deliberately low so you can trigger them easily in demos):
 *   >= 80 points → BLOCKED  (definite fraud)
 *   >= 40 points → REVIEW   (suspicious, needs human review)
 *    < 40 points → APPROVED (looks clean)
 */
@Component
public class RiskScorer {

    private static final int BLOCKED_THRESHOLD = 80;
    private static final int REVIEW_THRESHOLD  = 40;

    public FraudDecision decide(List<RuleResult> results) {
        int total = totalScore(results);
        if (total >= BLOCKED_THRESHOLD) return FraudDecision.BLOCKED;
        if (total >= REVIEW_THRESHOLD)  return FraudDecision.REVIEW;
        return FraudDecision.APPROVED;
    }

    public int totalScore(List<RuleResult> results) {
        return results.stream()
                .filter(RuleResult::triggered)
                .mapToInt(RuleResult::riskScore)
                .sum();
    }

    public String summariseReasons(List<RuleResult> results) {
        return results.stream()
                .filter(RuleResult::triggered)
                .map(RuleResult::reason)
                .collect(Collectors.joining("; "));
    }
}
