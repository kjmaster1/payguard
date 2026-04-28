package com.payguard.fraud.kafka;

import com.payguard.common.event.TransactionCreatedEvent;
import com.payguard.fraud.config.KafkaTopicConfig;
import com.payguard.fraud.service.FraudDetectionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.DltHandler;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.annotation.RetryableTopic;
import org.springframework.retry.annotation.Backoff;
import org.springframework.stereotype.Component;

/**
 * Consumes events from the "transactions.created" topic.
 *
 * @RetryableTopic behaviour:
 *   Attempt 1 — original topic (transactions.created)
 *   Attempt 2 — transactions.created-retry-0   (after 1s)
 *   Attempt 3 — transactions.created-retry-1   (after 2s)
 *   Attempt 4 — transactions.created-retry-2   (after 4s, capped at 10s)
 *   All failed → transactions.created.dlt      (Dead Letter Topic — inspect + replay manually)
 *
 * IMPORTANT: @Transactional is NOT on this method.
 * If it were, the DB would commit before Kafka commits the offset.
 * A crash between those two commits would re-deliver the event and attempt
 * to insert a duplicate row. Instead we push into @Transactional service
 * and rely on the UNIQUE constraint on transaction_id for idempotency.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class TransactionEventConsumer {

    private final FraudDetectionService fraudDetectionService;

    @RetryableTopic(
            attempts = "4",
            backoff = @Backoff(delay = 1000, multiplier = 2.0, maxDelay = 10000),
            dltTopicSuffix = ".dlt"
    )
    @KafkaListener(topics = KafkaTopicConfig.TRANSACTIONS_CREATED, groupId = "fraud-engine")
    public void onTransactionCreated(TransactionCreatedEvent event) {
        log.info("Received TransactionCreatedEvent transaction={} sender={} amount={} {}",
                event.transactionId(), event.senderId(), event.amount(), event.currency());
        fraudDetectionService.processTransaction(event);
    }

    @DltHandler
    public void onDeadLetter(TransactionCreatedEvent event) {
        // Log at ERROR level — this should trigger an alert in a production monitoring system.
        log.error("DEAD LETTER: TransactionCreatedEvent exhausted all retries. " +
                  "Manual intervention required. transaction={} sender={}",
                event.transactionId(), event.senderId());
    }
}
