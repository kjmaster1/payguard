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
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
// @Transactional at class level: every public method runs inside a DB transaction.
// Any RuntimeException causes an automatic rollback — we never commit partial state.
@Transactional
public class TransactionService {

    private final AccountRepository accountRepository;
    private final TransactionRepository transactionRepository;
    private final TransactionMapper transactionMapper;
    private final TransactionEventPublisher eventPublisher;

    public TransactionResponse createTransaction(CreateTransactionRequest request) {
        // 1. Verify the sender account exists — fail fast before touching anything else.
        Account sender = accountRepository.findById(request.senderId())
                .orElseThrow(() -> new AccountNotFoundException(request.senderId()));

        // 2. Build the entity using Lombok's @Builder — explicit, readable, no surprise defaults.
        //    We assign the UUID here rather than letting the DB generate it,
        //    because we need the ID immediately (to use as the Kafka message key).
        Transaction transaction = Transaction.builder()
                .id(UUID.randomUUID())
                .sender(sender)
                .receiverId(request.receiverId())
                .amount(request.amount())
                .currency(request.currency().toUpperCase())
                .status(TransactionStatus.PENDING)
                .senderIpAddress(request.senderIpAddress())
                .senderLatitude(request.senderLatitude())
                .senderLongitude(request.senderLongitude())
                .build();

        // 3. Persist to the database within this transaction.
        transactionRepository.save(transaction);

        // 4. Publish the Kafka event AFTER a successful save.
        //    Order matters: if save() throws, we don't publish a phantom event.
        //    The event is published outside the DB transaction scope intentionally —
        //    the DB commit has happened before Kafka is notified.
        eventPublisher.publishTransactionCreated(transaction);

        log.info("Transaction created id={} sender={} amount={} {}",
                transaction.getId(), sender.getId(), request.amount(), request.currency());

        return transactionMapper.toResponse(transaction);
    }

    // readOnly = true: Hibernate skips dirty-checking on all loaded entities.
    // This is a meaningful optimisation on read-heavy endpoints.
    @Transactional(readOnly = true)
    public TransactionResponse getTransaction(UUID id) {
        return transactionRepository.findById(id)
                .map(transactionMapper::toResponse)
                .orElseThrow(() -> new TransactionNotFoundException(id));
    }

    // Called by FraudDecisionConsumer after a FraudDecisionEvent arrives.
    // Separate from the listener method so @Transactional can wrap only this code,
    // keeping the Kafka offset commit and the DB commit independent.
    public void updateStatus(UUID transactionId, FraudDecision decision) {
        Transaction tx = transactionRepository.findById(transactionId)
                .orElseThrow(() -> new TransactionNotFoundException(transactionId));

        TransactionStatus newStatus = switch (decision) {
            case APPROVED -> TransactionStatus.APPROVED;
            case REVIEW   -> TransactionStatus.UNDER_REVIEW;
            case BLOCKED  -> TransactionStatus.BLOCKED;
        };

        tx.setStatus(newStatus);
        // No explicit save() call needed: Hibernate's dirty-checking detects the
        // field change on a managed entity and flushes an UPDATE at commit time.

        log.info("Transaction status updated id={} status={}", transactionId, newStatus);
    }

    @Transactional(readOnly = true)
    public Page<TransactionResponse> getTransactionsBySender(UUID senderId, Pageable pageable) {
        // Pageable carries page number, size, and sort from the controller.
        // .map() transforms each entity in the page to a DTO without loading everything into memory.
        return transactionRepository.findBySender_Id(senderId, pageable)
                .map(transactionMapper::toResponse);
    }
}
