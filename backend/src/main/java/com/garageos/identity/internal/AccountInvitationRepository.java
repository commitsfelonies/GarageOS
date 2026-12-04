package com.garageos.identity.internal;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

interface AccountInvitationRepository extends JpaRepository<AccountInvitationEntity, UUID> {

    List<AccountInvitationEntity> findAllByAccountIdOrderByCreatedAtDesc(UUID accountId);

    List<AccountInvitationEntity> findAllByAccountIdAndEmailIgnoreCaseAndStatus(
        UUID accountId,
        String email,
        String status
    );

    List<AccountInvitationEntity> findAllByEmailIgnoreCaseAndStatusOrderByCreatedAtDesc(
        String email,
        String status
    );

    Optional<AccountInvitationEntity> findByToken(String token);

    Optional<AccountInvitationEntity> findByIdAndAccountId(UUID id, UUID accountId);
}
