package com.payguard.fraud.service;

import com.payguard.common.enums.FraudDecision;
import com.payguard.common.event.TransactionCreatedEvent;
import com.payguard.fraud.domain.FraudDecisionRecord;
import com.payguard.fraud.kafka.FraudDecisionPublisher;
import com.payguard.fraud.metrics.FraudMetrics;
import com.payguard.fraud.repository.FraudDecisionRepository;
import com.payguard.fraud.rules.RuleEngine;
import com.payguard.fraud.rules.RuleResult;
import com.payguard.fraud.rules.RiskScorer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FraudDetectionServiceTest {

    @Mock private RuleEngine ruleEngine;
    @Mock private RiskScorer riskScorer;
    @Mock private FraudDecisionRepository fraudDecisionRepository;
    @Mock private FraudDecisionPublisher decisionPublisher;
    @Mock private FraudMetrics fraudMetrics;

    @InjectMocks private FraudDetectionService fraudDetectionService;

    private TransactionCreatedEvent buildEvent(UUID senderId) {
        return new TransactionCreatedEvent(
                UUID.randomUUID(), senderId, UUID.randomUUID(),
                new BigDecimal("100.00"), "GBP", "82.1.2.3",
                51.5074, -0.1278, Instant.now()
        );
    }

    @Test
    void processTransaction_cleanTransaction_savesApprovedDecision() {
        // GIVEN
        UUID senderId = UUID.randomUUID();
        TransactionCreatedEvent event = buildEvent(senderId);

        when(fraudDecisionRepository.findByTransactionId(event.transactionId()))
                .thenReturn(Optional.empty());
        when(ruleEngine.evaluate(event))
                .thenReturn(List.of(RuleResult.pass()));
        when(riskScorer.decide(any())).thenReturn(FraudDecision.APPROVED);
        when(riskScorer.totalScore(any())).thenReturn(0);
        when(riskScorer.summariseReasons(any())).thenReturn("");
        when(fraudDecisionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        // WHEN
        fraudDetectionService.processTransaction(event);

        // THEN — capture what was actually saved
        ArgumentCaptor<FraudDecisionRecord> captor = ArgumentCaptor.forClass(FraudDecisionRecord.class);
        verify(fraudDecisionRepository).save(captor.capture());

        FraudDecisionRecord saved = captor.getValue();
        assertThat(saved.getTransactionId()).isEqualTo(event.transactionId());
        assertThat(saved.getDecision()).isEqualTo(FraudDecision.APPROVED);
        assertThat(saved.getRiskScore()).isZero();
        assertThat(saved.getReason()).isNull();

        // Metrics must be incremented and event published after save
        verify(fraudMetrics).record(FraudDecision.APPROVED);
        verify(decisionPublisher).publishDecision(saved);
    }

    @Test
    void processTransaction_blacklistedSender_savesBlockedDecision() {
        // GIVEN
        TransactionCreatedEvent event = buildEvent(UUID.randomUUID());

        when(fraudDecisionRepository.findByTransactionId(event.transactionId()))
                .thenReturn(Optional.empty());
        when(ruleEngine.evaluate(event))
                .thenReturn(List.of(RuleResult.trigger(100, "blacklisted")));
        when(riskScorer.decide(any())).thenReturn(FraudDecision.BLOCKED);
        when(riskScorer.totalScore(any())).thenReturn(100);
        when(riskScorer.summariseReasons(any())).thenReturn("blacklisted");
        when(fraudDecisionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        // WHEN
        fraudDetectionService.processTransaction(event);

        // THEN
        ArgumentCaptor<FraudDecisionRecord> captor = ArgumentCaptor.forClass(FraudDecisionRecord.class);
        verify(fraudDecisionRepository).save(captor.capture());
        assertThat(captor.getValue().getDecision()).isEqualTo(FraudDecision.BLOCKED);
        assertThat(captor.getValue().getRiskScore()).isEqualTo(100);
        assertThat(captor.getValue().getReason()).isEqualTo("blacklisted");

        verify(fraudMetrics).record(FraudDecision.BLOCKED);
        verify(decisionPublisher).publishDecision(captor.getValue());
    }

    @Test
    void processTransaction_duplicateDelivery_skipsReprocessing() {
        // GIVEN — the decision already exists in the DB (Kafka re-delivered the event)
        TransactionCreatedEvent event = buildEvent(UUID.randomUUID());

        when(fraudDecisionRepository.findByTransactionId(event.transactionId()))
                .thenReturn(Optional.of(new FraudDecisionRecord()));

        // WHEN
        fraudDetectionService.processTransaction(event);

        // THEN — rule engine and save must NEVER be called
        verify(ruleEngine, never()).evaluate(any());
        verify(fraudDecisionRepository, never()).save(any());
        verify(decisionPublisher, never()).publishDecision(any());
    }
}
