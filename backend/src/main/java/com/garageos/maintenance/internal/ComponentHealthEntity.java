package com.garageos.maintenance.internal;

import com.garageos.maintenance.ComponentConditionStatus;
import com.garageos.maintenance.ComponentType;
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
@Table(name = "component_health_records")
class ComponentHealthEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "vehicle_id", nullable = false)
    private UUID vehicleId;

    @Enumerated(EnumType.STRING)
    @Column(name = "component_type", nullable = false, length = 40)
    private ComponentType componentType;

    @Column(name = "brand_model", length = 150)
    private String brandModel;

    @Column(name = "installed_date")
    private LocalDate installedDate;

    @Column(name = "installed_odometer")
    private Long installedOdometer;

    @Enumerated(EnumType.STRING)
    @Column(name = "condition_status", nullable = false, length = 30)
    private ComponentConditionStatus conditionStatus = ComponentConditionStatus.GOOD;

    @Column(name = "warranty_expiry_date")
    private LocalDate warrantyExpiryDate;

    @Column(columnDefinition = "TEXT")
    private String notes;

    @Column(name = "expected_interval_km")
    private Long expectedIntervalKm;

    @Column(name = "expected_interval_months")
    private Integer expectedIntervalMonths;

    @Column(name = "replacement_cost", precision = 12, scale = 2)
    private BigDecimal replacementCost;

    @Column(name = "last_inspected_date")
    private LocalDate lastInspectedDate;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    protected ComponentHealthEntity() {
    }

    ComponentHealthEntity(
        UUID vehicleId,
        ComponentType componentType,
        String brandModel,
        LocalDate installedDate,
        Long installedOdometer,
        ComponentConditionStatus conditionStatus,
        LocalDate warrantyExpiryDate,
        String notes,
        Long expectedIntervalKm,
        Integer expectedIntervalMonths,
        BigDecimal replacementCost,
        LocalDate lastInspectedDate
    ) {
        this.vehicleId = vehicleId;
        this.componentType = componentType;
        this.brandModel = trimOrNull(brandModel);
        this.installedDate = installedDate;
        this.installedOdometer = installedOdometer;
        this.conditionStatus = conditionStatus != null ? conditionStatus : ComponentConditionStatus.GOOD;
        this.warrantyExpiryDate = warrantyExpiryDate;
        this.notes = trimOrNull(notes);
        this.expectedIntervalKm = expectedIntervalKm;
        this.expectedIntervalMonths = expectedIntervalMonths;
        this.replacementCost = replacementCost;
        this.lastInspectedDate = lastInspectedDate;
    }

    void update(
        ComponentType componentType,
        String brandModel,
        LocalDate installedDate,
        Long installedOdometer,
        ComponentConditionStatus conditionStatus,
        LocalDate warrantyExpiryDate,
        String notes,
        Long expectedIntervalKm,
        Integer expectedIntervalMonths,
        BigDecimal replacementCost,
        LocalDate lastInspectedDate
    ) {
        this.componentType = componentType;
        this.brandModel = trimOrNull(brandModel);
        this.installedDate = installedDate;
        this.installedOdometer = installedOdometer;
        if (conditionStatus != null) {
            this.conditionStatus = conditionStatus;
        }
        this.warrantyExpiryDate = warrantyExpiryDate;
        this.notes = trimOrNull(notes);
        this.expectedIntervalKm = expectedIntervalKm;
        this.expectedIntervalMonths = expectedIntervalMonths;
        this.replacementCost = replacementCost;
        if (lastInspectedDate != null) {
            this.lastInspectedDate = lastInspectedDate;
        }
        this.updatedAt = Instant.now();
    }

    void applyInspection(LocalDate inspectedDate, ComponentConditionStatus status) {
        this.lastInspectedDate = inspectedDate;
        if (status != null) {
            this.conditionStatus = status;
        }
        this.updatedAt = Instant.now();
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

    ComponentType getComponentType() {
        return componentType;
    }

    String getBrandModel() {
        return brandModel;
    }

    LocalDate getInstalledDate() {
        return installedDate;
    }

    Long getInstalledOdometer() {
        return installedOdometer;
    }

    ComponentConditionStatus getConditionStatus() {
        return conditionStatus;
    }

    LocalDate getWarrantyExpiryDate() {
        return warrantyExpiryDate;
    }

    String getNotes() {
        return notes;
    }

    Instant getUpdatedAt() {
        return updatedAt;
    }

    Long getExpectedIntervalKm() {
        return expectedIntervalKm;
    }

    Integer getExpectedIntervalMonths() {
        return expectedIntervalMonths;
    }

    BigDecimal getReplacementCost() {
        return replacementCost;
    }

    LocalDate getLastInspectedDate() {
        return lastInspectedDate;
    }
}
