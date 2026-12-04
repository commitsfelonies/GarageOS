package com.garageos.identity.internal;

import com.garageos.identity.AccountType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "accounts")
class AccountEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, length = 150)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "account_type", nullable = false, length = 30)
    private AccountType accountType;

    @Column(name = "currency_code", nullable = false, length = 3)
    private String currencyCode = "INR";

    @Column(name = "distance_unit", nullable = false, length = 10)
    private String distanceUnit = "KM";

    @Column(name = "volume_unit", nullable = false, length = 10)
    private String volumeUnit = "L";

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    protected AccountEntity() {
    }

    AccountEntity(String name, AccountType accountType, String currencyCode, String distanceUnit, String volumeUnit) {
        this.name = name.trim();
        this.accountType = accountType;
        this.currencyCode = currencyCode != null ? currencyCode.toUpperCase() : "INR";
        this.distanceUnit = distanceUnit != null ? distanceUnit.toUpperCase() : "KM";
        this.volumeUnit = volumeUnit != null ? volumeUnit.toUpperCase() : "L";
    }

    UUID getId() {
        return id;
    }

    String getName() {
        return name;
    }

    AccountType getAccountType() {
        return accountType;
    }

    String getCurrencyCode() {
        return currencyCode;
    }

    String getDistanceUnit() {
        return distanceUnit;
    }

    String getVolumeUnit() {
        return volumeUnit;
    }
}
