package com.garageos.identity.internal;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

interface EmailVerificationTokenRepository extends JpaRepository<EmailVerificationTokenEntity, UUID> {

    Optional<EmailVerificationTokenEntity> findTopByEmailIgnoreCaseAndPurposeOrderByCreatedAtDesc(
        String email,
        String purpose
    );
}
