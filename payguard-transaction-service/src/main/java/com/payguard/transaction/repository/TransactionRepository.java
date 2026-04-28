package com.payguard.transaction.repository;

import com.payguard.transaction.domain.Transaction;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface TransactionRepository extends JpaRepository<Transaction, UUID> {

    // Spring Data parses this method name at startup:
    //   findBy            → SELECT ... WHERE
    //   Sender_Id         → t.sender.id  (underscore = navigate the relationship)
    //
    // The generated JPQL is roughly:
    //   SELECT t FROM Transaction t WHERE t.sender.id = :senderId
    //
    // Pageable carries page number, page size, and sort direction from the caller.
    // The return type Page<T> includes the results AND the total count,
    // which the frontend needs to render pagination controls.
    Page<Transaction> findBySender_Id(UUID senderId, Pageable pageable);

    // Used by the fraud engine status update (Phase 5).
    // Returning Optional forces the caller to explicitly handle "not found"
    // rather than silently receiving null.
    java.util.Optional<Transaction> findById(UUID id);
}
