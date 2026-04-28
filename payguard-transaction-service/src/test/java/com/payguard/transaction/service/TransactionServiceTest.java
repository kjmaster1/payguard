package com.payguard.transaction.service;

import com.payguard.common.enums.FraudDecision;
import com.payguard.common.enums.TransactionStatus;
import com.payguard.transaction.domain.Account;
import com.payguard.transaction.domain.Transaction;
import com.payguard.transaction.dto.CreateTransactionRequest;
import com.payguard.transaction.dto.TransactionResponse;
import com.payguard.transaction.exception.AccountNotFoundException;
import com.payguard.transaction.exception.TransactionNotFoundException;
import com.payguard.transaction.kafka.TransactionEventPublisher;
import com.payguard.transaction.mapper.TransactionMapper;
import com.payguard.transaction.repository.AccountRepository;
import com.payguard.transaction.repository.TransactionRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

// @ExtendWith(MockitoExtension.class): no Spring context, no Docker, no database.
// Mockito creates and injects mocks. Tests run in < 100ms each.
@ExtendWith(MockitoExtension.class)
class TransactionServiceTest {

    // @Mock creates a test double that records calls and returns configured responses.
    @Mock private AccountRepository accountRepository;
    @Mock private TransactionRepository transactionRepository;
    @Mock private TransactionMapper transactionMapper;
    @Mock private TransactionEventPublisher eventPublisher;

    // @InjectMocks creates the real TransactionService and injects the mocks above.
    @InjectMocks private TransactionService transactionService;

    @Test
    void createTransaction_withValidRequest_savesEntityWithPendingStatus() {
        // GIVEN — set up the world the test needs
        UUID senderId = UUID.randomUUID();
        Account sender = Account.builder()
                .id(senderId)
                .ownerName("Alice")
                .balance(new BigDecimal("2000.00"))
                .createdAt(Instant.now())
                .build();

        CreateTransactionRequest request = new CreateTransactionRequest(
                senderId, UUID.randomUUID(),
                new BigDecimal("150.00"), "GBP",
                "82.45.12.200", 51.5074, -0.1278
        );

        when(accountRepository.findById(senderId)).thenReturn(Optional.of(sender));
        // save() returns what it receives — simulates Hibernate behaviour
        when(transactionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(transactionMapper.toResponse(any())).thenReturn(
                new TransactionResponse(UUID.randomUUID(), senderId, request.receiverId(),
                        request.amount(), "GBP", TransactionStatus.PENDING,
                        request.senderIpAddress(), Instant.now()));

        // WHEN
        TransactionResponse response = transactionService.createTransaction(request);

        // THEN — capture what was actually passed to save()
        // ArgumentCaptor lets us inspect the exact object that crossed the boundary
        ArgumentCaptor<Transaction> captor = ArgumentCaptor.forClass(Transaction.class);
        verify(transactionRepository).save(captor.capture());

        Transaction saved = captor.getValue();
        assertThat(saved.getStatus()).isEqualTo(TransactionStatus.PENDING);
        assertThat(saved.getAmount()).isEqualByComparingTo(new BigDecimal("150.00"));
        assertThat(saved.getCurrency()).isEqualTo("GBP");
        assertThat(saved.getSender()).isEqualTo(sender);
        assertThat(saved.getId()).isNotNull();

        // The event must be published after a successful save
        verify(eventPublisher).publishTransactionCreated(saved);
        assertThat(response).isNotNull();
    }

    @Test
    void createTransaction_withUnknownSenderId_throwsAccountNotFoundException() {
        // GIVEN
        UUID unknownId = UUID.randomUUID();
        when(accountRepository.findById(unknownId)).thenReturn(Optional.empty());

        CreateTransactionRequest request = new CreateTransactionRequest(
                unknownId, UUID.randomUUID(),
                new BigDecimal("50.00"), "GBP",
                "10.0.0.1", null, null
        );

        // WHEN / THEN — exception is thrown before any save or publish
        assertThatThrownBy(() -> transactionService.createTransaction(request))
                .isInstanceOf(AccountNotFoundException.class)
                .hasMessageContaining(unknownId.toString());

        // These must NEVER be called when the account doesn't exist
        verify(transactionRepository, never()).save(any());
        verify(eventPublisher, never()).publishTransactionCreated(any());
    }

    @Test
    void createTransaction_normalisesCurrencyToUpperCase() {
        // GIVEN — client sends lowercase currency code
        UUID senderId = UUID.randomUUID();
        Account sender = Account.builder().id(senderId).ownerName("Bob")
                .balance(BigDecimal.TEN).createdAt(Instant.now()).build();

        CreateTransactionRequest request = new CreateTransactionRequest(
                senderId, UUID.randomUUID(),
                BigDecimal.ONE, "gbp", "1.2.3.4", null, null
        );

        when(accountRepository.findById(senderId)).thenReturn(Optional.of(sender));
        when(transactionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(transactionMapper.toResponse(any())).thenReturn(
                new TransactionResponse(UUID.randomUUID(), senderId, request.receiverId(),
                        BigDecimal.ONE, "GBP", TransactionStatus.PENDING, "1.2.3.4", Instant.now()));

        // WHEN
        transactionService.createTransaction(request);

        // THEN — saved entity always has uppercase currency regardless of what client sent
        ArgumentCaptor<Transaction> captor = ArgumentCaptor.forClass(Transaction.class);
        verify(transactionRepository).save(captor.capture());
        assertThat(captor.getValue().getCurrency()).isEqualTo("GBP");
    }

    @Test
    void updateStatus_approvedDecision_setsTransactionStatusToApproved() {
        // GIVEN
        UUID txId = UUID.randomUUID();
        Transaction tx = Transaction.builder()
                .id(txId)
                .status(TransactionStatus.PENDING)
                .build();

        when(transactionRepository.findById(txId)).thenReturn(Optional.of(tx));

        // WHEN
        transactionService.updateStatus(txId, FraudDecision.APPROVED);

        // THEN — Hibernate dirty-checking updates the managed entity; no explicit save() needed
        assertThat(tx.getStatus()).isEqualTo(TransactionStatus.APPROVED);
    }

    @Test
    void updateStatus_reviewDecision_setsTransactionStatusToUnderReview() {
        UUID txId = UUID.randomUUID();
        Transaction tx = Transaction.builder().id(txId).status(TransactionStatus.PENDING).build();
        when(transactionRepository.findById(txId)).thenReturn(Optional.of(tx));

        transactionService.updateStatus(txId, FraudDecision.REVIEW);

        assertThat(tx.getStatus()).isEqualTo(TransactionStatus.UNDER_REVIEW);
    }

    @Test
    void updateStatus_blockedDecision_setsTransactionStatusToBlocked() {
        UUID txId = UUID.randomUUID();
        Transaction tx = Transaction.builder().id(txId).status(TransactionStatus.PENDING).build();
        when(transactionRepository.findById(txId)).thenReturn(Optional.of(tx));

        transactionService.updateStatus(txId, FraudDecision.BLOCKED);

        assertThat(tx.getStatus()).isEqualTo(TransactionStatus.BLOCKED);
    }

    @Test
    void updateStatus_unknownTransactionId_throwsTransactionNotFoundException() {
        UUID unknownId = UUID.randomUUID();
        when(transactionRepository.findById(unknownId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> transactionService.updateStatus(unknownId, FraudDecision.APPROVED))
                .isInstanceOf(TransactionNotFoundException.class)
                .hasMessageContaining(unknownId.toString());
    }
}
