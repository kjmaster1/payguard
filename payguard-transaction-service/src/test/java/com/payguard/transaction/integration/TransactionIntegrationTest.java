package com.payguard.transaction.integration;

import com.payguard.common.enums.TransactionStatus;
import com.payguard.transaction.domain.Account;
import com.payguard.transaction.dto.CreateTransactionRequest;
import com.payguard.transaction.dto.ErrorResponse;
import com.payguard.transaction.dto.TransactionResponse;
import com.payguard.transaction.repository.AccountRepository;
import com.payguard.transaction.repository.TransactionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.testcontainers.containers.KafkaContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

// RANDOM_PORT: Spring starts on a random free port, preventing conflicts
// if tests run in parallel. TestRestTemplate is pre-configured to use it.
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Testcontainers
class TransactionIntegrationTest {

    // @Container: Testcontainers starts this Docker container before any test runs
    //             and stops it when the test class is finished.
    // static: the container is shared across all tests in this class (faster).
    //         One container start-up cost, not one per test.
    // @ServiceConnection: Spring Boot reads the container's random port and host,
    //                     then overwrites the datasource URL in application.yml
    //                     automatically. No @DynamicPropertySource needed.
    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16");

    // KafkaContainer uses the Confluent image — the most stable Testcontainers option.
    // Our docker-compose uses apache/kafka; both brokers are Kafka-protocol compatible,
    // so tests written against Confluent behave identically in production.
    @Container
    @ServiceConnection
    static KafkaContainer kafka = new KafkaContainer(DockerImageName.parse("confluentinc/cp-kafka:7.7.1"));

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private TransactionRepository transactionRepository;

    private Account testAccount;

    // @BeforeEach runs before every single test, giving each test a clean slate.
    @BeforeEach
    void setUp() {
        transactionRepository.deleteAll();
        accountRepository.deleteAll();

        testAccount = accountRepository.save(Account.builder()
                .id(UUID.randomUUID())
                .ownerName("Integration Test User")
                .balance(new BigDecimal("10000.00"))
                .createdAt(Instant.now())
                .build());
    }

    @Test
    void postTransaction_validRequest_returns201WithPendingStatus() {
        // GIVEN
        CreateTransactionRequest request = new CreateTransactionRequest(
                testAccount.getId(),
                UUID.randomUUID(),
                new BigDecimal("500.00"),
                "GBP",
                "81.100.22.5",
                51.5074,
                -0.1278
        );

        // WHEN — makes a real HTTP POST to the running Spring Boot instance
        ResponseEntity<TransactionResponse> response = restTemplate.postForEntity(
                "/api/v1/transactions", request, TransactionResponse.class);

        // THEN
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().status()).isEqualTo(TransactionStatus.PENDING);
        assertThat(response.getBody().amount()).isEqualByComparingTo(new BigDecimal("500.00"));
        assertThat(response.getBody().id()).isNotNull();

        // Verify the entity actually landed in the real PostgreSQL database
        assertThat(transactionRepository.findById(response.getBody().id())).isPresent();
    }

    @Test
    void postTransaction_unknownSenderId_returns404() {
        // GIVEN — a sender UUID that was never inserted
        CreateTransactionRequest request = new CreateTransactionRequest(
                UUID.randomUUID(), UUID.randomUUID(),
                new BigDecimal("100.00"), "GBP",
                "10.0.0.1", null, null
        );

        // WHEN
        ResponseEntity<ErrorResponse> response = restTemplate.postForEntity(
                "/api/v1/transactions", request, ErrorResponse.class);

        // THEN
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().message()).contains("Account not found");
    }

    @Test
    void postTransaction_missingAmount_returns400WithValidationMessage() {
        // GIVEN — amount is null (violates @NotNull)
        CreateTransactionRequest request = new CreateTransactionRequest(
                testAccount.getId(), UUID.randomUUID(),
                null, "GBP", "10.0.0.1", null, null
        );

        // WHEN
        ResponseEntity<ErrorResponse> response = restTemplate.postForEntity(
                "/api/v1/transactions", request, ErrorResponse.class);

        // THEN
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().errors()).isNotEmpty();
    }

    @Test
    void getTransaction_existingId_returnsTransaction() {
        // GIVEN — first create a transaction
        CreateTransactionRequest request = new CreateTransactionRequest(
                testAccount.getId(), UUID.randomUUID(),
                new BigDecimal("75.00"), "USD", "5.5.5.5", null, null
        );
        ResponseEntity<TransactionResponse> created = restTemplate.postForEntity(
                "/api/v1/transactions", request, TransactionResponse.class);
        UUID transactionId = created.getBody().id();

        // WHEN
        ResponseEntity<TransactionResponse> response = restTemplate.getForEntity(
                "/api/v1/transactions/" + transactionId, TransactionResponse.class);

        // THEN
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody().id()).isEqualTo(transactionId);
        assertThat(response.getBody().currency()).isEqualTo("USD");
    }
}
