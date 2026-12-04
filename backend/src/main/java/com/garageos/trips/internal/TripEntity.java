package com.garageos.trips.internal;

import com.garageos.trips.TripPurpose;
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
@Table(name = "vehicle_trips")
class TripEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "account_id", nullable = false)
    private UUID accountId;

    @Column(name = "vehicle_id", nullable = false)
    private UUID vehicleId;

    @Column(name = "driver_user_id")
    private UUID driverUserId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private TripPurpose purpose = TripPurpose.PERSONAL;

    @Column(nullable = false, length = 150)
    private String origin;

    @Column(nullable = false, length = 150)
    private String destination;

    @Column(name = "trip_date", nullable = false)
    private LocalDate tripDate;

    @Column(name = "start_odometer", nullable = false)
    private long startOdometer;

    @Column(name = "end_odometer")
    private Long endOdometer;

    @Column(name = "distance_km", nullable = false)
    private long distanceKm;

    @Column(name = "fuel_cost", nullable = false, precision = 12, scale = 2)
    private BigDecimal fuelCost = BigDecimal.ZERO;

    @Column(name = "other_trip_expense", nullable = false, precision = 12, scale = 2)
    private BigDecimal otherTripExpense = BigDecimal.ZERO;

    @Column(name = "record_other_expense_in_ledger", nullable = false)
    private boolean recordOtherExpenseInLedger = false;

    @Column(columnDefinition = "TEXT")
    private String notes;

    @Column(name = "created_by_user_id")
    private UUID createdByUserId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    protected TripEntity() {
    }

    TripEntity(
        UUID accountId,
        UUID vehicleId,
        UUID driverUserId,
        TripPurpose purpose,
        String origin,
        String destination,
        LocalDate tripDate,
        long startOdometer,
        Long endOdometer,
        long distanceKm,
        BigDecimal fuelCost,
        BigDecimal otherTripExpense,
        boolean recordOtherExpenseInLedger,
        String notes,
        UUID createdByUserId
    ) {
        this.accountId = accountId;
        this.vehicleId = vehicleId;
        this.driverUserId = driverUserId;
        this.purpose = purpose != null ? purpose : TripPurpose.PERSONAL;
        this.origin = origin.trim();
        this.destination = destination.trim();
        this.tripDate = tripDate != null ? tripDate : LocalDate.now();
        this.startOdometer = startOdometer;
        this.endOdometer = endOdometer;
        this.distanceKm = distanceKm;
        this.fuelCost = fuelCost != null ? fuelCost : BigDecimal.ZERO;
        this.otherTripExpense = otherTripExpense != null ? otherTripExpense : BigDecimal.ZERO;
        this.recordOtherExpenseInLedger = recordOtherExpenseInLedger;
        this.notes = notes != null && !notes.isBlank() ? notes.trim() : null;
        this.createdByUserId = createdByUserId;
    }

    UUID getId() {
        return id;
    }

    UUID getAccountId() {
        return accountId;
    }

    UUID getVehicleId() {
        return vehicleId;
    }

    UUID getDriverUserId() {
        return driverUserId;
    }

    TripPurpose getPurpose() {
        return purpose;
    }

    String getOrigin() {
        return origin;
    }

    String getDestination() {
        return destination;
    }

    LocalDate getTripDate() {
        return tripDate;
    }

    long getStartOdometer() {
        return startOdometer;
    }

    Long getEndOdometer() {
        return endOdometer;
    }

    long getDistanceKm() {
        return distanceKm;
    }

    BigDecimal getFuelCost() {
        return fuelCost;
    }

    BigDecimal getOtherTripExpense() {
        return otherTripExpense;
    }

    boolean isRecordOtherExpenseInLedger() {
        return recordOtherExpenseInLedger;
    }

    String getNotes() {
        return notes;
    }

    Instant getCreatedAt() {
        return createdAt;
    }
}
