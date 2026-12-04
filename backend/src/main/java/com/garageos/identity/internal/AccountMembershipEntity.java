package com.garageos.identity.internal;

import com.garageos.identity.AccountRole;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "account_memberships")
class AccountMembershipEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "account_id", nullable = false)
    private AccountEntity account;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private UserEntity user;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private AccountRole role;

    @Column(name = "joined_at", nullable = false, updatable = false)
    private Instant joinedAt = Instant.now();

    protected AccountMembershipEntity() {
    }

    AccountMembershipEntity(AccountEntity account, UserEntity user, AccountRole role) {
        this.account = account;
        this.user = user;
        this.role = role;
    }

    UUID getId() {
        return id;
    }

    AccountEntity getAccount() {
        return account;
    }

    UserEntity getUser() {
        return user;
    }

    AccountRole getRole() {
        return role;
    }

    void setRole(AccountRole role) {
        this.role = role;
    }

    Instant getJoinedAt() {
        return joinedAt;
    }
}
