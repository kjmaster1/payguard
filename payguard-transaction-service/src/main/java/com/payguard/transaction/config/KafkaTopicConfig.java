package com.payguard.transaction.config;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

@Configuration
public class KafkaTopicConfig {

    // Constants so topic names are never magic strings scattered through the code.
    // Other classes import these rather than typing "transactions.created" by hand.
    public static final String TRANSACTIONS_CREATED     = "transactions.created";
    public static final String FRAUD_DECISIONS          = "fraud.decisions";
    public static final String TRANSACTIONS_CREATED_DLQ = "transactions.created.dlq";

    // Spring Kafka's KafkaAdmin bean (auto-configured) detects all NewTopic beans
    // and creates the topics in Kafka if they do not already exist.
    // Running this on every startup is safe — Kafka ignores creation requests
    // for topics that already exist.

    @Bean
    public NewTopic transactionsCreatedTopic() {
        return TopicBuilder.name(TRANSACTIONS_CREATED)
                // 3 partitions = up to 3 consumer instances can process in parallel.
                // Kafka assigns each partition to exactly one consumer in a group.
                .partitions(3)
                // 1 replica is fine for local dev. In production this would be >= 2.
                .replicas(1)
                .build();
    }

    // Declared here so this service can consume FraudDecisionEvents in Phase 5.
    // The Fraud Engine will also declare this topic — Kafka handles the duplicate
    // declaration gracefully (idempotent creation).
    @Bean
    public NewTopic fraudDecisionsTopic() {
        return TopicBuilder.name(FRAUD_DECISIONS)
                .partitions(3)
                .replicas(1)
                .build();
    }

    // Dead-letter queue: if the Fraud Engine fails to process an event after
    // retries, it lands here for manual inspection rather than being lost.
    @Bean
    public NewTopic transactionsCreatedDlqTopic() {
        return TopicBuilder.name(TRANSACTIONS_CREATED_DLQ)
                .partitions(1)
                .replicas(1)
                .build();
    }
}
