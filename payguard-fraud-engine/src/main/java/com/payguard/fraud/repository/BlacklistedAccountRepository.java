package com.payguard.fraud.repository;

import com.payguard.fraud.domain.BlacklistedAccount;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface BlacklistedAccountRepository extends JpaRepository<BlacklistedAccount, UUID> {

    // Spring Data derives: SELECT COUNT(*) > 0 FROM blacklisted_accounts WHERE sender_id = ?
    boolean existsBySenderId(UUID senderId);
}
