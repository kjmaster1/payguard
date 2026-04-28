package com.payguard.transaction.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "accounts")
@Getter
@Setter
@Builder
@NoArgsConstructor       // Required by JPA — the spec mandates a no-args constructor
@AllArgsConstructor      // Required by Lombok's @Builder when @NoArgsConstructor is also present
public class Account {

    @Id
    @Column(nullable = false, updatable = false)
    private UUID id;

    @Column(name = "owner_name", nullable = false)
    private String ownerName;

    // BigDecimal maps to NUMERIC in SQL — exact decimal arithmetic, no rounding.
    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal balance;

    // @CreationTimestamp: Hibernate sets this automatically the first time
    // the entity is persisted. We never set it in application code.
    // updatable = false ensures it can never be changed by a subsequent save().
    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;
}
