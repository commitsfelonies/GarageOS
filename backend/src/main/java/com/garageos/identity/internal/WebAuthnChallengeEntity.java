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
@Table(name = "webauthn_challenges")
class WebAuthnChallengeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, unique = true, length = 255)
    private String challenge;

    @Column(name = "user_id")
    private UUID userId;

    @Column(name = "ceremony_type", nullable = false, length = 20)
    private String ceremonyType;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "consumed_at")
    private Instant consumedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    protected WebAuthnChallengeEntity() {
    }

    WebAuthnChallengeEntity(String challenge, UUID userId, String ceremonyType, Instant expiresAt) {
        this.challenge = challenge;
        this.userId = userId;
        this.ceremonyType = ceremonyType;
        this.expiresAt = expiresAt;
    }

    void consume(Instant now) {
        this.consumedAt = now;
    }

    UUID getId() {
        return id;
    }

    String getChallenge() {
        return challenge;
    }

    UUID getUserId() {
        return userId;
    }

    String getCeremonyType() {
        return ceremonyType;
    }

    Instant getExpiresAt() {
        return expiresAt;
    }

    boolean isConsumed() {
        return consumedAt != null;
    }

    boolean isExpired(Instant now) {
        return expiresAt.isBefore(now);
    }
}
