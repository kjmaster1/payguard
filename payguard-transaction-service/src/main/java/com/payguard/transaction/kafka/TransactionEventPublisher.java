package com.payguard.transaction.kafka;

import com.payguard.common.event.TransactionCreatedEvent;
import com.payguard.transaction.config.KafkaTopicConfig;
import com.payguard.transaction.domain.Transaction;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class TransactionEventPublisher {

    // KafkaTemplate<K, V>: K is the message key type, V is the value type.
    // Spring auto-configures this bean using the kafka.producer settings in application.yml.
    private final KafkaTemplate<String, TransactionCreatedEvent> kafkaTemplate;

    public void publishTransactionCreated(Transaction transaction) {
        TransactionCreatedEvent event = new TransactionCreatedEvent(
                transaction.getId(),
                transaction.getSender().getId(),
                transaction.getReceiverId(),
                transaction.getAmount(),
                transaction.getCurrency(),
                transaction.getSenderIpAddress(),
                transaction.getSenderLatitude(),
                transaction.getSenderLongitude(),
                transaction.getCreatedAt()
        );

        // send() is non-blocking — it buffers the message and returns a CompletableFuture.
        // The message key is the transaction ID string.
        // Kafka routes messages with the same key to the same partition, guaranteeing
        // that all events for one transaction are ordered within that partition.
        kafkaTemplate.send(KafkaTopicConfig.TRANSACTIONS_CREATED, transaction.getId().toString(), event)
                .whenComplete((result, ex) -> {
                    if (ex != null) {
                        // Log the failure but do not re-throw. The HTTP response has
                        // already been committed. A retry/DLQ mechanism handles this.
                        log.error("Failed to publish TransactionCreatedEvent for transaction={}",
                                transaction.getId(), ex);
                    } else {
                        log.debug("Published TransactionCreatedEvent transaction={} partition={} offset={}",
                                transaction.getId(),
                                result.getRecordMetadata().partition(),
                                result.getRecordMetadata().offset());
                    }
                });
    }
}
