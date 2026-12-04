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
@Table(name = "users")
class UserEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, unique = true, length = 255)
    private String email;

    @Column(name = "password_hash", length = 255)
    private String passwordHash;

    @Column(name = "full_name", nullable = false, length = 150)
    private String fullName;

    @Column(length = 30)
    private String phone;

    @Column(name = "phone_e164", length = 20)
    private String phoneE164;

    @Column(name = "phone_verified_at")
    private Instant phoneVerifiedAt;

    @Column(name = "email_verified_at")
    private Instant emailVerifiedAt;

    @Column(name = "is_active", nullable = false)
    private boolean isActive = true;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    protected UserEntity() {
    }

    UserEntity(String email, String passwordHash, String fullName, String phone) {
        this.email = email.toLowerCase().trim();
        this.passwordHash = passwordHash;
        this.fullName = fullName.trim();
        this.phone = phone != null ? phone.trim() : null;
    }

    UUID getId() {
        return id;
    }

    String getEmail() {
        return email;
    }

    String getPasswordHash() {
        return passwordHash;
    }

    String getFullName() {
        return fullName;
    }

    String getPhone() {
        return phone;
    }

    void linkVerifiedPhone(String phoneE164, Instant verifiedAt) {
        this.phone = phoneE164;
        this.phoneE164 = phoneE164;
        this.phoneVerifiedAt = verifiedAt;
        this.updatedAt = Instant.now();
    }

    void markEmailVerified(Instant verifiedAt) {
        this.emailVerifiedAt = verifiedAt;
        this.updatedAt = Instant.now();
    }

    void updatePasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
        this.updatedAt = Instant.now();
    }

    String getPhoneE164() {
        return phoneE164;
    }

    Instant getPhoneVerifiedAt() {
        return phoneVerifiedAt;
    }

    Instant getEmailVerifiedAt() {
        return emailVerifiedAt;
    }

    boolean isActive() {
        return isActive;
    }

    Instant getCreatedAt() {
        return createdAt;
    }
}
