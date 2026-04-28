package com.payguard.transaction.repository;

import com.payguard.transaction.domain.Account;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

// JpaRepository<Account, UUID> gives us save(), findById(), findAll(),
// delete(), count(), and paginated variants — all for free.
// We add no custom methods here because the service only needs findById().
public interface AccountRepository extends JpaRepository<Account, UUID> {
}
