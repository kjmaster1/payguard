package com.payguard.fraud.rules;

import com.payguard.common.event.TransactionCreatedEvent;
import com.payguard.fraud.repository.FraudDecisionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

/**
 * Detects card-testing attacks: a fraudster makes many small transactions quickly
 * to verify a stolen card is live before attempting a large withdrawal.
 *
 * Counts how many transactions the same sender had decisions for in the last hour.
 * >= 5 triggers 50 risk points (REVIEW on its own; BLOCKED if combined with other rules).
 */
@Component
@RequiredArgsConstructor
public class VelocityRule implements FraudRule {

    private static final int MAX_PER_HOUR = 5;

    private final FraudDecisionRepository fraudDecisionRepository;

    @Override
    public RuleResult evaluate(TransactionCreatedEvent event) {
        Instant oneHourAgo = Instant.now().minus(1, ChronoUnit.HOURS);
        long count = fraudDecisionRepository.countBySenderIdSince(event.senderId(), oneHourAgo);

        if (count >= MAX_PER_HOUR) {
            return RuleResult.trigger(50,
                    "Sender made " + count + " transactions in the last hour (limit: " + MAX_PER_HOUR + ")");
        }
        return RuleResult.pass();
    }
}
