package com.payguard.notification.integration;

import com.payguard.common.enums.FraudDecision;
import com.payguard.common.event.FraudDecisionEvent;
import com.payguard.notification.config.KafkaTopicConfig;
import com.payguard.notification.domain.Alert;
import com.payguard.notification.dto.AlertResponse;
import com.payguard.notification.repository.AlertRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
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
class NotificationIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16");

    @Container
    @ServiceConnection
    static KafkaContainer kafka = new KafkaContainer(DockerImageName.parse("confluentinc/cp-kafka:7.7.1"));

    @Autowired private KafkaTemplate<String, FraudDecisionEvent> kafkaTemplate;
    @Autowired private AlertRepository alertRepository;
    @Autowired private TestRestTemplate restTemplate;

    @BeforeEach
    void setUp() {
        alertRepository.deleteAll();
    }

    @Test
    void publishEvent_blockedDecision_createsAlertInDb() {
        // GIVEN
        UUID txId = UUID.randomUUID();
        FraudDecisionEvent event = new FraudDecisionEvent(
                txId, UUID.randomUUID(), new BigDecimal("6000.00"), "GBP",
                FraudDecision.BLOCKED, 100, "blacklisted", Instant.now()
        );

        // WHEN
        kafkaTemplate.send(KafkaTopicConfig.FRAUD_DECISIONS, txId.toString(), event);

        // THEN — Awaitility polls until the consumer processes the event asynchronously
        await().atMost(30, TimeUnit.SECONDS).untilAsserted(() -> {
            Optional<Alert> alert = alertRepository.findByTransactionId(txId);
            assertThat(alert).isPresent();
            assertThat(alert.get().getDecision()).isEqualTo(FraudDecision.BLOCKED);
            assertThat(alert.get().getRiskScore()).isEqualTo(100);
            assertThat(alert.get().isAcknowledged()).isFalse();
            assertThat(alert.get().getReason()).isEqualTo("blacklisted");
        });
    }

    @Test
    void getAlert_afterKafkaConsumption_returnsCorrectData() {
        // GIVEN — publish and wait for the consumer to create the alert
        UUID txId = UUID.randomUUID();
        FraudDecisionEvent event = new FraudDecisionEvent(
                txId, UUID.randomUUID(), new BigDecimal("250.00"), "USD",
                FraudDecision.REVIEW, 55, "high amount; suspicious ip", Instant.now()
        );
        kafkaTemplate.send(KafkaTopicConfig.FRAUD_DECISIONS, txId.toString(), event);

        await().atMost(30, TimeUnit.SECONDS).until(
                () -> alertRepository.findByTransactionId(txId).isPresent()
        );

        UUID alertId = alertRepository.findByTransactionId(txId).get().getId();

        // WHEN — query the REST API
        ResponseEntity<AlertResponse> response = restTemplate.getForEntity(
                "/api/v1/alerts/" + alertId, AlertResponse.class);

        // THEN
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().decision()).isEqualTo(FraudDecision.REVIEW);
        assertThat(response.getBody().acknowledged()).isFalse();
        assertThat(response.getBody().currency()).isEqualTo("USD");
    }

    @Test
    void acknowledgeAlert_setsAcknowledgedTrue() {
        // GIVEN — create an alert directly in the DB (no need to go through Kafka for this test)
        Alert alert = Alert.builder()
                .id(UUID.randomUUID())
                .transactionId(UUID.randomUUID())
                .senderId(UUID.randomUUID())
                .amount(new BigDecimal("100.00"))
                .currency("GBP")
                .decision(FraudDecision.BLOCKED)
                .riskScore(100)
                .reason("blacklisted")
                .build();
        alertRepository.save(alert);

        // WHEN
        ResponseEntity<AlertResponse> response = restTemplate.exchange(
                "/api/v1/alerts/" + alert.getId() + "/acknowledge",
                org.springframework.http.HttpMethod.PATCH,
                null,
                AlertResponse.class
        );

        // THEN
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody().acknowledged()).isTrue();

        // Verify it persisted
        assertThat(alertRepository.findById(alert.getId()).get().isAcknowledged()).isTrue();
    }
}
