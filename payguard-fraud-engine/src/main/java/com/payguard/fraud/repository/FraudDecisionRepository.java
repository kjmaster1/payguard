package com.payguard.fraud.repository;

import com.payguard.fraud.domain.FraudDecisionRecord;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface FraudDecisionRepository extends JpaRepository<FraudDecisionRecord, UUID> {

    Optional<FraudDecisionRecord> findByTransactionId(UUID transactionId);

    // JPQL query (operates on entity class names, not table names).
    // Used by VelocityRule to count how many decisions a sender triggered in the last N minutes.
    @Query("SELECT COUNT(f) FROM FraudDecisionRecord f WHERE f.senderId = :senderId AND f.decidedAt >= :since")
    long countBySenderIdSince(@Param("senderId") UUID senderId, @Param("since") Instant since);

    Page<FraudDecisionRecord> findBySenderId(UUID senderId, Pageable pageable);
}
