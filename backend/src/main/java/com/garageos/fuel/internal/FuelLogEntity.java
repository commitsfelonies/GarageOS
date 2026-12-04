package com.garageos.fuel.internal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "fuel_logs")
class FuelLogEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "vehicle_id", nullable = false)
    private UUID vehicleId;

    @Column(name = "odometer_reading", nullable = false)
    private long odometerReading;

    @Column(nullable = false, precision = 10, scale = 3)
    private BigDecimal quantity;

    @Column(name = "unit_price", nullable = false, precision = 10, scale = 3)
    private BigDecimal unitPrice;

    @Column(name = "total_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal totalAmount;

    @Column(name = "is_full_tank", nullable = false)
    private boolean isFullTank = true;

    @Column(name = "fuel_grade", length = 40)
    private String fuelGrade;

    @Column(name = "station_name", length = 150)
    private String stationName;

    @Column(name = "calculated_efficiency", precision = 10, scale = 3)
    private BigDecimal calculatedEfficiency;

    @Column(name = "fueled_at", nullable = false)
    private Instant fueledAt;

    @Column(columnDefinition = "TEXT")
    private String notes;

    @Column(name = "created_by_user_id")
    private UUID createdByUserId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    protected FuelLogEntity() {
    }

    FuelLogEntity(
        UUID vehicleId,
        long odometerReading,
        BigDecimal quantity,
        BigDecimal unitPrice,
        BigDecimal totalAmount,
        boolean isFullTank,
        String fuelGrade,
        String stationName,
        Instant fueledAt,
        String notes,
        UUID createdByUserId
    ) {
        this.vehicleId = vehicleId;
        this.odometerReading = odometerReading;
        this.quantity = quantity;
        this.unitPrice = unitPrice;
        this.totalAmount = totalAmount;
        this.isFullTank = isFullTank;
        this.fuelGrade = trimOrNull(fuelGrade);
        this.stationName = trimOrNull(stationName);
        this.fueledAt = fueledAt;
        this.notes = trimOrNull(notes);
        this.createdByUserId = createdByUserId;
    }

    void update(
        long odometerReading,
        BigDecimal quantity,
        BigDecimal unitPrice,
        BigDecimal totalAmount,
        boolean isFullTank,
        String fuelGrade,
        String stationName,
        Instant fueledAt,
        String notes
    ) {
        this.odometerReading = odometerReading;
        this.quantity = quantity;
        this.unitPrice = unitPrice;
        this.totalAmount = totalAmount;
        this.isFullTank = isFullTank;
        this.fuelGrade = trimOrNull(fuelGrade);
        this.stationName = trimOrNull(stationName);
        this.fueledAt = fueledAt;
        this.notes = trimOrNull(notes);
    }

    void setCalculatedEfficiency(BigDecimal calculatedEfficiency) {
        this.calculatedEfficiency = calculatedEfficiency;
    }

    private static String trimOrNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }

    UUID getId() {
        return id;
    }

    UUID getVehicleId() {
        return vehicleId;
    }

    long getOdometerReading() {
        return odometerReading;
    }

    BigDecimal getQuantity() {
        return quantity;
    }

    BigDecimal getUnitPrice() {
        return unitPrice;
    }

    BigDecimal getTotalAmount() {
        return totalAmount;
    }

    boolean isFullTank() {
        return isFullTank;
    }

    String getFuelGrade() {
        return fuelGrade;
    }

    String getStationName() {
        return stationName;
    }

    BigDecimal getCalculatedEfficiency() {
        return calculatedEfficiency;
    }

    Instant getFueledAt() {
        return fueledAt;
    }

    String getNotes() {
        return notes;
    }

    UUID getCreatedByUserId() {
        return createdByUserId;
    }

    Instant getCreatedAt() {
        return createdAt;
    }
}
