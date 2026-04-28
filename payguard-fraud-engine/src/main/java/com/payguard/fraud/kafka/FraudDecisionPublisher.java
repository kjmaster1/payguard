package com.payguard.fraud.kafka;

import com.payguard.common.event.FraudDecisionEvent;
import com.payguard.fraud.config.KafkaTopicConfig;
import com.payguard.fraud.domain.FraudDecisionRecord;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class FraudDecisionPublisher {

    private final KafkaTemplate<String, FraudDecisionEvent> kafkaTemplate;

    public void publishDecision(FraudDecisionRecord record) {
        FraudDecisionEvent event = new FraudDecisionEvent(
                record.getTransactionId(),
                record.getSenderId(),
                record.getAmount(),
                record.getCurrency(),
                record.getDecision(),
                record.getRiskScore(),
                record.getReason(),
                record.getDecidedAt()
        );

        // Key = transactionId keeps all events for one transaction on the same partition,
        // guaranteeing ordered delivery to downstream consumers.
        kafkaTemplate.send(KafkaTopicConfig.FRAUD_DECISIONS, record.getTransactionId().toString(), event)
                .whenComplete((result, ex) -> {
                    if (ex != null) {
                        log.error("Failed to publish FraudDecisionEvent for transaction={}",
                                record.getTransactionId(), ex);
                    } else {
                        log.debug("Published FraudDecisionEvent transaction={} decision={} partition={} offset={}",
                                record.getTransactionId(), record.getDecision(),
                                result.getRecordMetadata().partition(),
                                result.getRecordMetadata().offset());
                    }
                });
    }
}
