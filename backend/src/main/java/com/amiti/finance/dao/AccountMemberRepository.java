package com.amiti.finance.dao;

import com.amiti.finance.entity.AccountMember;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public interface AccountMemberRepository extends JpaRepository<AccountMember, UUID> {
    List<AccountMember> findAllByAccountId(UUID accountId);

    List<AccountMember> findAllByUserId(UUID userId);

    Optional<AccountMember> findByAccountIdAndUserId(UUID accountId, UUID userId);

    List<AccountMember> findAllByUserIdAndAccountIdIn(UUID userId, Set<UUID> accountIds);
}
