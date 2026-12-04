package com.garageos.identity.internal;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

interface MobileOtpChallengeRepository extends JpaRepository<MobileOtpChallengeEntity, UUID> {

    Optional<MobileOtpChallengeEntity> findTopByPhoneHashAndPurposeOrderByCreatedAtDesc(
        String phoneHash,
        String purpose
    );
}
