package com.garageos.identity.internal;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

interface AccountMembershipRepository extends JpaRepository<AccountMembershipEntity, UUID> {

    @Query("""
        select m from AccountMembershipEntity m
        join fetch m.account a
        where m.user.id = :userId
        order by a.createdAt asc
        """)
    List<AccountMembershipEntity> findAllByUserIdWithAccount(UUID userId);

    @Query("""
        select m from AccountMembershipEntity m
        join fetch m.user u
        where m.account.id = :accountId
        order by m.joinedAt asc
        """)
    List<AccountMembershipEntity> findAllByAccountIdWithUser(UUID accountId);

    Optional<AccountMembershipEntity> findByAccountIdAndUserId(UUID accountId, UUID userId);
}
