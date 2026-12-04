package com.garageos.identity.internal;

import com.garageos.identity.AccountRole;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "account_invitations")
class AccountInvitationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "account_id", nullable = false)
    private AccountEntity account;

    @Column(nullable = false, length = 255)
    private String email;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private AccountRole role;

    @Column(nullable = false, unique = true, length = 120)
    private String token;

    @Column(name = "invited_by_user_id")
    private UUID invitedByUserId;

    @Column(nullable = false, length = 20)
    private String status = "PENDING";

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    protected AccountInvitationEntity() {
    }

    AccountInvitationEntity(
        AccountEntity account,
        String email,
        AccountRole role,
        String token,
        UUID invitedByUserId,
        Instant expiresAt
    ) {
        this.account = account;
        this.email = email.trim().toLowerCase();
        this.role = role;
        this.token = token;
        this.invitedByUserId = invitedByUserId;
        this.expiresAt = expiresAt;
    }

    void markAccepted() {
        this.status = "ACCEPTED";
    }

    void markRevoked() {
        this.status = "REVOKED";
    }

    boolean isPendingAt(Instant now) {
        return "PENDING".equals(status) && expiresAt.isAfter(now);
    }

    UUID getId() {
        return id;
    }

    AccountEntity getAccount() {
        return account;
    }

    String getEmail() {
        return email;
    }

    AccountRole getRole() {
        return role;
    }

    String getToken() {
        return token;
    }

    UUID getInvitedByUserId() {
        return invitedByUserId;
    }

    String getStatus() {
        return status;
    }

    Instant getExpiresAt() {
        return expiresAt;
    }

    Instant getCreatedAt() {
        return createdAt;
    }
}
