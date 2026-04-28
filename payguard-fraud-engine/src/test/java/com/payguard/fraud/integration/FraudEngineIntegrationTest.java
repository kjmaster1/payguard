package com.payguard.fraud.integration;

import com.payguard.common.enums.FraudDecision;
import com.payguard.common.event.TransactionCreatedEvent;
import com.payguard.fraud.config.KafkaTopicConfig;
import com.payguard.fraud.domain.BlacklistedAccount;
import com.payguard.fraud.domain.FraudDecisionRecord;
import com.payguard.fraud.repository.BlacklistedAccountRepository;
import com.payguard.fraud.repository.FraudDecisionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.kafka.core.KafkaTemplate;
import org.testcontainers.containers.KafkaContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Testcontainers
class FraudEngineIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16");

    @Container
    @ServiceConnection
    static KafkaContainer kafka = new KafkaContainer(DockerImageName.parse("confluentinc/cp-kafka:7.7.1"));

    @Autowired
    private KafkaTemplate<String, TransactionCreatedEvent> kafkaTemplate;

    @Autowired
    private FraudDecisionRepository fraudDecisionRepository;

    @Autowired
    private BlacklistedAccountRepository blacklistedAccountRepository;

    @BeforeEach
    void setUp() {
        fraudDecisionRepository.deleteAll();
        blacklistedAccountRepository.deleteAll();
    }

    @Test
    void publishEvent_cleanTransaction_savesApprovedDecision() {
        // GIVEN
        UUID txId = UUID.randomUUID();
        TransactionCreatedEvent event = new TransactionCreatedEvent(
                txId, UUID.randomUUID(), UUID.randomUUID(),
                new BigDecimal("100.00"), "GBP", "82.10.5.200",
                51.5074, -0.1278, Instant.now()
        );

        // WHEN — publish directly to Kafka, bypassing the HTTP layer
        kafkaTemplate.send(KafkaTopicConfig.TRANSACTIONS_CREATED, txId.toString(), event);

        // THEN — Awaitility polls until the consumer processes the event (async).
        // We wait up to 30 seconds; the consumer typically responds in under 2 seconds.
        await().atMost(30, TimeUnit.SECONDS).untilAsserted(() -> {
            Optional<FraudDecisionRecord> decision = fraudDecisionRepository.findByTransactionId(txId);
            assertThat(decision).isPresent();
            assertThat(decision.get().getDecision()).isEqualTo(FraudDecision.APPROVED);
            assertThat(decision.get().getRiskScore()).isZero();
        });
    }

    @Test
    void publishEvent_blacklistedSender_savesBlockedDecision() {
        // GIVEN — blacklist the sender before the event arrives
        UUID senderId = UUID.randomUUID();
        blacklistedAccountRepository.save(BlacklistedAccount.builder()
                .id(UUID.randomUUID())
                .senderId(senderId)
                .reason("Known fraudster")
                .build());

        UUID txId = UUID.randomUUID();
        TransactionCreatedEvent event = new TransactionCreatedEvent(
                txId, senderId, UUID.randomUUID(),
                new BigDecimal("250.00"), "USD", "90.0.0.1",
                null, null, Instant.now()
        );

        // WHEN
        kafkaTemplate.send(KafkaTopicConfig.TRANSACTIONS_CREATED, txId.toString(), event);

        // THEN
        await().atMost(30, TimeUnit.SECONDS).untilAsserted(() -> {
            Optional<FraudDecisionRecord> decision = fraudDecisionRepository.findByTransactionId(txId);
            assertThat(decision).isPresent();
            assertThat(decision.get().getDecision()).isEqualTo(FraudDecision.BLOCKED);
            assertThat(decision.get().getRiskScore()).isGreaterThanOrEqualTo(100);
            assertThat(decision.get().getReason()).contains("blacklisted");
        });
    }

    @Test
    void publishEvent_highAmountAndSuspiciousIp_savesReviewDecision() {
        // GIVEN — £6,000 (30 pts) + private IP 192.168.x.x (25 pts) = 55 pts → REVIEW
        UUID txId = UUID.randomUUID();
        TransactionCreatedEvent event = new TransactionCreatedEvent(
                txId, UUID.randomUUID(), UUID.randomUUID(),
                new BigDecimal("6000.00"), "GBP", "192.168.1.100",
                null, null, Instant.now()
        );

        // WHEN
        kafkaTemplate.send(KafkaTopicConfig.TRANSACTIONS_CREATED, txId.toString(), event);

        // THEN
        await().atMost(30, TimeUnit.SECONDS).untilAsserted(() -> {
            Optional<FraudDecisionRecord> decision = fraudDecisionRepository.findByTransactionId(txId);
            assertThat(decision).isPresent();
            assertThat(decision.get().getDecision()).isEqualTo(FraudDecision.REVIEW);
        });
    }
}
