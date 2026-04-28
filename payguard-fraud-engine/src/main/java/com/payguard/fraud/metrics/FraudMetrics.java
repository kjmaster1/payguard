package com.payguard.fraud.metrics;

import com.payguard.common.enums.FraudDecision;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.stereotype.Component;

/**
 * Custom Micrometer counters for fraud decisions.
 *
 * All three counters share the same metric name ("fraud.decisions") but differ
 * by the "decision" tag. Prometheus scrapes them as:
 *   fraud_decisions_total{decision="APPROVED"} 42
 *   fraud_decisions_total{decision="REVIEW"}    7
 *   fraud_decisions_total{decision="BLOCKED"}   3
 *
 * Grafana can then build a pie chart or alert when BLOCKED rate spikes.
 */
@Component
public class FraudMetrics {

    private final Counter approvedCounter;
    private final Counter reviewCounter;
    private final Counter blockedCounter;

    public FraudMetrics(MeterRegistry registry) {
        this.approvedCounter = Counter.builder("fraud.decisions")
                .tag("decision", FraudDecision.APPROVED.name())
                .description("Number of transactions approved by the fraud engine")
                .register(registry);

        this.reviewCounter = Counter.builder("fraud.decisions")
                .tag("decision", FraudDecision.REVIEW.name())
                .description("Number of transactions flagged for manual review")
                .register(registry);

        this.blockedCounter = Counter.builder("fraud.decisions")
                .tag("decision", FraudDecision.BLOCKED.name())
                .description("Number of transactions blocked as fraudulent")
                .register(registry);
    }

    public void record(FraudDecision decision) {
        switch (decision) {
            case APPROVED -> approvedCounter.increment();
            case REVIEW   -> reviewCounter.increment();
            case BLOCKED  -> blockedCounter.increment();
        }
    }
}
