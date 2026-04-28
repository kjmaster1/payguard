package com.payguard.fraud.rules;

import com.payguard.common.enums.FraudDecision;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

// Pure unit test — no Spring context, no mocks. RiskScorer has no dependencies.
class RiskScorerTest {

    private final RiskScorer scorer = new RiskScorer();

    @Test
    void decide_noRulesTriggered_returnsApproved() {
        List<RuleResult> results = List.of(RuleResult.pass(), RuleResult.pass());
        assertThat(scorer.decide(results)).isEqualTo(FraudDecision.APPROVED);
        assertThat(scorer.totalScore(results)).isZero();
    }

    @Test
    void decide_scoreBelow40_returnsApproved() {
        // HighAmountRule alone (30 pts) is not enough to trigger REVIEW
        List<RuleResult> results = List.of(
                RuleResult.trigger(30, "high amount"),
                RuleResult.pass()
        );
        assertThat(scorer.decide(results)).isEqualTo(FraudDecision.APPROVED);
    }

    @Test
    void decide_scoreBetween40And79_returnsReview() {
        // HighAmount (30) + SuspiciousIp (25) = 55 → REVIEW
        List<RuleResult> results = List.of(
                RuleResult.trigger(30, "high amount"),
                RuleResult.trigger(25, "suspicious ip")
        );
        assertThat(scorer.decide(results)).isEqualTo(FraudDecision.REVIEW);
        assertThat(scorer.totalScore(results)).isEqualTo(55);
    }

    @Test
    void decide_scoreAt80OrAbove_returnsBlocked() {
        // BlacklistRule alone (100 pts) → BLOCKED
        List<RuleResult> results = List.of(RuleResult.trigger(100, "blacklisted"));
        assertThat(scorer.decide(results)).isEqualTo(FraudDecision.BLOCKED);
    }

    @Test
    void summariseReasons_onlyIncludesTriggeredRules() {
        List<RuleResult> results = List.of(
                RuleResult.trigger(30, "high amount"),
                RuleResult.pass(),
                RuleResult.trigger(25, "suspicious ip")
        );
        String reasons = scorer.summariseReasons(results);
        assertThat(reasons).isEqualTo("high amount; suspicious ip");
    }
}
