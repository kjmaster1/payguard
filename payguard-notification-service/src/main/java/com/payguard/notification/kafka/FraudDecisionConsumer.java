package com.payguard.notification.kafka;

import com.payguard.common.event.FraudDecisionEvent;
import com.payguard.notification.config.KafkaTopicConfig;
import com.payguard.notification.service.AlertService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.DltHandler;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.annotation.RetryableTopic;
import org.springframework.retry.annotation.Backoff;
import org.springframework.stereotype.Component;

/**
 * Third and final consumer of fraud.decisions.
 * Consumer group "notification-service" is independent of
 * "transaction-service" and "fraud-engine" — each group gets every message.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class FraudDecisionConsumer {

    private final AlertService alertService;

    @RetryableTopic(
            attempts = "4",
            backoff = @Backoff(delay = 1000, multiplier = 2.0, maxDelay = 10000),
            dltTopicSuffix = ".dlt"
    )
    @KafkaListener(topics = KafkaTopicConfig.FRAUD_DECISIONS, groupId = "notification-service")
    public void onFraudDecision(FraudDecisionEvent event) {
        log.info("Received FraudDecisionEvent transaction={} decision={} score={}",
                event.transactionId(), event.decision(), event.riskScore());
        alertService.createAlert(event);
    }

    @DltHandler
    public void onDeadLetter(FraudDecisionEvent event) {
        log.error("DEAD LETTER: FraudDecisionEvent permanently failed for notification. " +
                  "Alert will not be created. transaction={} decision={}",
                event.transactionId(), event.decision());
    }
}
