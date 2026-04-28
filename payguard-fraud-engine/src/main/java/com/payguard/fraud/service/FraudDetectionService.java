package com.payguard.fraud.service;

import com.payguard.common.enums.FraudDecision;
import com.payguard.common.event.TransactionCreatedEvent;
import com.payguard.fraud.domain.FraudDecisionRecord;
import com.payguard.fraud.exception.FraudDecisionNotFoundException;
import com.payguard.fraud.kafka.FraudDecisionPublisher;
import com.payguard.fraud.metrics.FraudMetrics;
import com.payguard.fraud.repository.FraudDecisionRepository;
import com.payguard.fraud.rules.RuleEngine;
import com.payguard.fraud.rules.RuleResult;
import com.payguard.fraud.rules.RiskScorer;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class FraudDetectionService {

    private final RuleEngine ruleEngine;
    private final RiskScorer riskScorer;
    private final FraudDecisionRepository fraudDecisionRepository;
    private final FraudDecisionPublisher decisionPublisher;
    private final FraudMetrics fraudMetrics;

    /**
     * Core processing pipeline called by the Kafka consumer.
     *
     * Annotated @Transactional (not the Kafka listener method) so the DB commit
     * and Kafka offset commit remain independent — see TransactionEventConsumer for details.
     *
     * Idempotency: if a decision already exists for this transaction (re-delivery scenario),
     * we skip re-processing rather than throwing a duplicate-key exception.
     */
    @Transactional
    public void processTransaction(TransactionCreatedEvent event) {
        if (fraudDecisionRepository.findByTransactionId(event.transactionId()).isPresent()) {
            log.warn("Transaction {} already processed — skipping duplicate delivery", event.transactionId());
            return;
        }

        List<RuleResult> results = ruleEngine.evaluate(event);
        FraudDecision decision  = riskScorer.decide(results);
        int score               = riskScorer.totalScore(results);
        String reasons          = riskScorer.summariseReasons(results);

        FraudDecisionRecord record = FraudDecisionRecord.builder()
                .id(UUID.randomUUID())
                .transactionId(event.transactionId())
                .senderId(event.senderId())
                .amount(event.amount())
                .currency(event.currency())
                .decision(decision)
                .riskScore(score)
                .reason(reasons.isEmpty() ? null : reasons)
                .build();

        fraudDecisionRepository.save(record);
        fraudMetrics.record(decision);

        // Publish AFTER save. If the publish fails, the DB row already exists,
        // so a re-delivery via @RetryableTopic hits the idempotency guard above.
        decisionPublisher.publishDecision(record);

        log.info("Fraud decision: transaction={} decision={} score={} reasons={}",
                event.transactionId(), decision, score, reasons);
    }

    @Transactional(readOnly = true)
    public FraudDecisionRecord getByTransactionId(UUID transactionId) {
        return fraudDecisionRepository.findByTransactionId(transactionId)
                .orElseThrow(() -> new FraudDecisionNotFoundException(transactionId));
    }

    @Transactional(readOnly = true)
    public Page<FraudDecisionRecord> getDecisions(Pageable pageable) {
        return fraudDecisionRepository.findAll(pageable);
    }
}
