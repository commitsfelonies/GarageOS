package com.garageos.identity.internal;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

interface WebAuthnCredentialRepository extends JpaRepository<WebAuthnCredentialEntity, UUID> {

    List<WebAuthnCredentialEntity> findByUserIdOrderByCreatedAtDesc(UUID userId);

    Optional<WebAuthnCredentialEntity> findByCredentialId(String credentialId);

    void deleteByIdAndUserId(UUID id, UUID userId);
}
