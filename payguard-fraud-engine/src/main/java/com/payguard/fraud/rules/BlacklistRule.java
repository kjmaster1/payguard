package com.payguard.fraud.rules;

import com.payguard.common.event.TransactionCreatedEvent;
import com.payguard.fraud.repository.BlacklistedAccountRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Immediately flags any transaction from a known bad actor.
 * 100 points alone pushes total score to >= 80, guaranteeing BLOCKED.
 *
 * The blacklist is stored in the database so operations teams can add/remove
 * entries at runtime without redeploying the service.
 */
@Component
@RequiredArgsConstructor
public class BlacklistRule implements FraudRule {

    private final BlacklistedAccountRepository blacklistedAccountRepository;

    @Override
    public RuleResult evaluate(TransactionCreatedEvent event) {
        if (blacklistedAccountRepository.existsBySenderId(event.senderId())) {
            return RuleResult.trigger(100, "Sender " + event.senderId() + " is blacklisted");
        }
        return RuleResult.pass();
    }
}
