package com.payguard.transaction.domain;

import com.payguard.common.enums.TransactionStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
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
@Table(name = "transactions")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Transaction {

    @Id
    @Column(nullable = false, updatable = false)
    private UUID id;

    // LAZY fetch: Hibernate does NOT load the Account row until getSender() is called.
    // This is a critical performance decision — without LAZY, every transaction query
    // would join the accounts table even when we only need the transaction data.
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "sender_id", nullable = false)
    private Account sender;

    // receiver_id is stored as a raw UUID column, not a FK relationship.
    // Receivers may be external accounts not present in our accounts table.
    @Column(name = "receiver_id", nullable = false)
    private UUID receiverId;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal amount;

    @Column(nullable = false, length = 3)
    private String currency;

    // EnumType.STRING stores "PENDING", "APPROVED" etc. as text.
    // EnumType.ORDINAL (the default) stores 0, 1, 2 — dangerous because
    // reordering the enum silently corrupts all existing rows.
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TransactionStatus status;

    @Column(name = "sender_ip_address", nullable = false, length = 45)
    private String senderIpAddress;

    // Nullable — the client may not provide geolocation data.
    @Column(name = "sender_latitude")
    private Double senderLatitude;

    @Column(name = "sender_longitude")
    private Double senderLongitude;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;
}
