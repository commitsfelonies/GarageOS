package com.garageos.garage.internal;

import com.garageos.garage.ValuationSource;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "vehicle_valuations")
class VehicleValuationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "vehicle_id", nullable = false)
    private UUID vehicleId;

    @Column(name = "valuation_date", nullable = false)
    private LocalDate valuationDate;

    @Column(name = "estimated_value", nullable = false, precision = 14, scale = 2)
    private BigDecimal estimatedValue;

    @Enumerated(EnumType.STRING)
    @Column(name = "valuation_source", nullable = false, length = 30)
    private ValuationSource valuationSource = ValuationSource.USER_ESTIMATED;

    @Column(name = "provider_name", length = 150)
    private String providerName;

    @Column(length = 500)
    private String notes;

    @Column(name = "created_by_user_id")
    private UUID createdByUserId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    protected VehicleValuationEntity() {
    }

    VehicleValuationEntity(
        UUID vehicleId,
        LocalDate valuationDate,
        BigDecimal estimatedValue,
        ValuationSource valuationSource,
        String providerName,
        String notes,
        UUID createdByUserId
    ) {
        this.vehicleId = vehicleId;
        this.valuationDate = valuationDate != null ? valuationDate : LocalDate.now();
        this.estimatedValue = estimatedValue;
        this.valuationSource = valuationSource != null ? valuationSource : ValuationSource.USER_ESTIMATED;
        this.providerName = providerName != null && !providerName.isBlank() ? providerName.trim() : null;
        this.notes = notes != null && !notes.isBlank() ? notes.trim() : null;
        this.createdByUserId = createdByUserId;
    }

    UUID getId() {
        return id;
    }

    UUID getVehicleId() {
        return vehicleId;
    }

    LocalDate getValuationDate() {
        return valuationDate;
    }

    BigDecimal getEstimatedValue() {
        return estimatedValue;
    }

    ValuationSource getValuationSource() {
        return valuationSource;
    }

    String getProviderName() {
        return providerName;
    }

    String getNotes() {
        return notes;
    }

    Instant getCreatedAt() {
        return createdAt;
    }
}
