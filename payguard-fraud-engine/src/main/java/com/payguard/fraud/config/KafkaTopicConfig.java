package com.payguard.fraud.config;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

@Configuration
public class KafkaTopicConfig {

    public static final String TRANSACTIONS_CREATED = "transactions.created";
    public static final String FRAUD_DECISIONS      = "fraud.decisions";

    // The Fraud Engine reads transactions.created (created by Transaction Service)
    // and writes to fraud.decisions (read by Notification Service and Transaction Service).
    // Declaring NewTopic beans here is idempotent: Kafka ignores the call if the topic exists.
    @Bean
    public NewTopic fraudDecisionsTopic() {
        return TopicBuilder.name(FRAUD_DECISIONS)
                .partitions(3)
                .replicas(1)
                .build();
    }
}
