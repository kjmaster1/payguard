package com.payguard.transaction.kafka;

import com.payguard.common.event.FraudDecisionEvent;
import com.payguard.transaction.config.KafkaTopicConfig;
import com.payguard.transaction.service.TransactionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.DltHandler;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.annotation.RetryableTopic;
import org.springframework.retry.annotation.Backoff;
import org.springframework.stereotype.Component;

/**
 * Consumes fraud decisions and keeps the Transaction record's status in sync.
 *
 * Consumer group "transaction-service" is independent of "fraud-engine" and
 * "notification-service". All three groups receive every message on fraud.decisions
 * simultaneously — this is Kafka's fan-out pub/sub pattern.
 *
 * @RetryableTopic provides automatic retry with exponential backoff identical
 * to the Fraud Engine consumer, so transient DB failures don't drop events.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class FraudDecisionConsumer {

    private final TransactionService transactionService;

    @RetryableTopic(
            attempts = "4",
            backoff = @Backoff(delay = 1000, multiplier = 2.0, maxDelay = 10000),
            dltTopicSuffix = ".dlt"
    )
    @KafkaListener(topics = KafkaTopicConfig.FRAUD_DECISIONS, groupId = "transaction-service")
    public void onFraudDecision(FraudDecisionEvent event) {
        log.info("Received FraudDecisionEvent transaction={} decision={} score={}",
                event.transactionId(), event.decision(), event.riskScore());
        // Delegate to @Transactional service method — never put @Transactional here.
        // The listener method commits the Kafka offset after returning; the DB
        // transaction commits inside updateStatus(). Keeping them separate means
        // a crash between the two commits causes re-delivery, not silent data loss.
        transactionService.updateStatus(event.transactionId(), event.decision());
    }

    @DltHandler
    public void onDeadLetter(FraudDecisionEvent event) {
        log.error("DEAD LETTER: FraudDecisionEvent exhausted all retries. " +
                  "Transaction status will remain PENDING. transaction={} decision={}",
                event.transactionId(), event.decision());
    }
}
