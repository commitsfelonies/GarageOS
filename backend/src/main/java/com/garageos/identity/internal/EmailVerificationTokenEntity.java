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
@Table(name = "email_verification_tokens")
class EmailVerificationTokenEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, length = 255)
    private String email;

    @Column(name = "token_hash", nullable = false, length = 128)
    private String tokenHash;

    @Column(nullable = false, length = 30)
    private String purpose;

    @Column(name = "phone_e164", length = 20)
    private String phoneE164;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "attempt_count", nullable = false)
    private int attemptCount = 0;

    @Column(name = "max_attempts", nullable = false)
    private int maxAttempts = 5;

    @Column(name = "consumed_at")
    private Instant consumedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    protected EmailVerificationTokenEntity() {
    }

    EmailVerificationTokenEntity(
        String email,
        String tokenHash,
        String purpose,
        String phoneE164,
        Instant expiresAt,
        int maxAttempts
    ) {
        this.email = email.toLowerCase().trim();
        this.tokenHash = tokenHash;
        this.purpose = purpose;
        this.phoneE164 = phoneE164;
        this.expiresAt = expiresAt;
        this.maxAttempts = maxAttempts;
    }

    void incrementAttempt() {
        this.attemptCount++;
    }

    void consume(Instant now) {
        this.consumedAt = now;
    }

    String getEmail() {
        return email;
    }

    String getTokenHash() {
        return tokenHash;
    }

    String getPurpose() {
        return purpose;
    }

    String getPhoneE164() {
        return phoneE164;
    }

    Instant getExpiresAt() {
        return expiresAt;
    }

    int getAttemptCount() {
        return attemptCount;
    }

    int getMaxAttempts() {
        return maxAttempts;
    }

    Instant getCreatedAt() {
        return createdAt;
    }

    boolean isConsumed() {
        return consumedAt != null;
    }

    boolean isExpired(Instant now) {
        return expiresAt.isBefore(now);
    }

    boolean isAttemptsExhausted() {
        return attemptCount >= maxAttempts;
    }
}
