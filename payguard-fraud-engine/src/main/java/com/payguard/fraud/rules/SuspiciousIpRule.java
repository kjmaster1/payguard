package com.payguard.fraud.rules;

import com.payguard.common.event.TransactionCreatedEvent;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Flags transactions originating from RFC 1918 private address ranges.
 *
 * A real payment from a legitimate customer arrives from a public IP.
 * Seeing a private IP on an externally-facing API strongly suggests
 * the request came from inside the network — either a misconfigured proxy
 * or an insider threat attempting to bypass gateway-level rate limiting.
 *
 * Weight: 25 pts. Enough to push a high-amount transaction into REVIEW.
 */
@Component
public class SuspiciousIpRule implements FraudRule {

    private static final List<String> PRIVATE_PREFIXES =
            List.of("10.", "172.16.", "192.168.", "127.");

    @Override
    public RuleResult evaluate(TransactionCreatedEvent event) {
        String ip = event.senderIpAddress();
        if (ip == null || ip.isBlank()) {
            return RuleResult.pass();
        }

        boolean isSuspicious = PRIVATE_PREFIXES.stream().anyMatch(ip::startsWith);
        if (isSuspicious) {
            return RuleResult.trigger(25, "Suspicious private-range IP address: " + ip);
        }
        return RuleResult.pass();
    }
}
