package com.garageos.identity.internal;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

interface WebAuthnChallengeRepository extends JpaRepository<WebAuthnChallengeEntity, UUID> {

    Optional<WebAuthnChallengeEntity> findByChallengeAndCeremonyType(String challenge, String ceremonyType);
}
