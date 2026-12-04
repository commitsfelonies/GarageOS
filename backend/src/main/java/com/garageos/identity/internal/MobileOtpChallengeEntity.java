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
@Table(name = "mobile_otp_challenges")
class MobileOtpChallengeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "phone_hash", nullable = false, length = 64)
    private String phoneHash;

    @Column(name = "otp_hash", nullable = false, length = 128)
    private String otpHash;

    @Column(nullable = false, length = 30)
    private String purpose;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "resend_available_at", nullable = false)
    private Instant resendAvailableAt;

    @Column(name = "attempt_count", nullable = false)
    private int attemptCount = 0;

    @Column(name = "max_attempts", nullable = false)
    private int maxAttempts = 5;

    @Column(name = "consumed_at")
    private Instant consumedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    protected MobileOtpChallengeEntity() {
    }

    MobileOtpChallengeEntity(
        String phoneHash,
        String otpHash,
        String purpose,
        Instant expiresAt,
        Instant resendAvailableAt,
        int maxAttempts
    ) {
        this.phoneHash = phoneHash;
        this.otpHash = otpHash;
        this.purpose = purpose;
        this.expiresAt = expiresAt;
        this.resendAvailableAt = resendAvailableAt;
        this.maxAttempts = maxAttempts;
    }

    void incrementAttempt() {
        this.attemptCount++;
    }

    void consume(Instant now) {
        this.consumedAt = now;
    }

    UUID getId() {
        return id;
    }

    String getPhoneHash() {
        return phoneHash;
    }

    String getOtpHash() {
        return otpHash;
    }

    String getPurpose() {
        return purpose;
    }

    Instant getExpiresAt() {
        return expiresAt;
    }

    Instant getResendAvailableAt() {
        return resendAvailableAt;
    }

    int getAttemptCount() {
        return attemptCount;
    }

    int getMaxAttempts() {
        return maxAttempts;
    }

    Instant getConsumedAt() {
        return consumedAt;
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
