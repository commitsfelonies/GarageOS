package com.garageos.identity.internal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "webauthn_credentials")
class WebAuthnCredentialEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "credential_id", nullable = false, unique = true, length = 512)
    private String credentialId;

    @Column(name = "public_key_cose", nullable = false, columnDefinition = "TEXT")
    private String publicKeyCose;

    @Column(name = "sign_count", nullable = false)
    private long signCount = 0L;

    @Column(length = 64)
    private String aaguid;

    @Column(name = "transports_json", length = 255)
    private String transportsJson;

    @Column(nullable = false, length = 120)
    private String label = "Device Passkey";

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "last_used_at")
    private Instant lastUsedAt;

    protected WebAuthnCredentialEntity() {
    }

    WebAuthnCredentialEntity(
        UUID userId,
        String credentialId,
        String publicKeyCose,
        long signCount,
        String aaguid,
        String transportsJson,
        String label
    ) {
        this.userId = userId;
        this.credentialId = credentialId;
        this.publicKeyCose = publicKeyCose;
        this.signCount = signCount;
        this.aaguid = aaguid;
        this.transportsJson = transportsJson;
        this.label = label != null && !label.isBlank() ? label.trim() : "Device Passkey";
    }

    void recordUsage(long newSignCount, Instant now) {
        this.signCount = Math.max(this.signCount, newSignCount);
        this.lastUsedAt = now;
    }

    UUID getId() {
        return id;
    }

    UUID getUserId() {
        return userId;
    }

    String getCredentialId() {
        return credentialId;
    }

    String getPublicKeyCose() {
        return publicKeyCose;
    }

    long getSignCount() {
        return signCount;
    }

    String getAaguid() {
        return aaguid;
    }

    String getTransportsJson() {
        return transportsJson;
    }

    String getLabel() {
        return label;
    }

    Instant getCreatedAt() {
        return createdAt;
    }

    Instant getLastUsedAt() {
        return lastUsedAt;
    }
}
