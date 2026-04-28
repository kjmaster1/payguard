package com.payguard.notification.config;

import org.springframework.context.annotation.Configuration;

@Configuration
public class KafkaTopicConfig {

    // The Notification Service only consumes — it does not produce to any topic.
    // Topic creation for fraud.decisions is handled by the Fraud Engine and
    // Transaction Service; declaring it here would be redundant.
    public static final String FRAUD_DECISIONS = "fraud.decisions";
}
