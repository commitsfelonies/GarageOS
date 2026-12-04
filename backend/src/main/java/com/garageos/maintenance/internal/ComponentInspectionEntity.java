package com.garageos.maintenance.internal;

import com.garageos.maintenance.ComponentConditionStatus;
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
@Table(name = "component_inspection_logs")
class ComponentInspectionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "component_id", nullable = false)
    private UUID componentId;

    @Column(name = "vehicle_id", nullable = false)
    private UUID vehicleId;

    @Column(name = "inspected_date", nullable = false)
    private LocalDate inspectedDate;

    @Column(name = "odometer_at_inspection")
    private Long odometerAtInspection;

    @Enumerated(EnumType.STRING)
    @Column(name = "condition_status", nullable = false, length = 30)
    private ComponentConditionStatus conditionStatus;

    @Column(columnDefinition = "TEXT")
    private String notes;

    @Column(name = "inspection_cost", nullable = false, precision = 12, scale = 2)
    private BigDecimal inspectionCost = BigDecimal.ZERO;

    @Column(name = "created_by_user_id")
    private UUID createdByUserId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    protected ComponentInspectionEntity() {
    }

    ComponentInspectionEntity(
        UUID componentId,
        UUID vehicleId,
        LocalDate inspectedDate,
        Long odometerAtInspection,
        ComponentConditionStatus conditionStatus,
        String notes,
        BigDecimal inspectionCost,
        UUID createdByUserId
    ) {
        this.componentId = componentId;
        this.vehicleId = vehicleId;
        this.inspectedDate = inspectedDate != null ? inspectedDate : LocalDate.now();
        this.odometerAtInspection = odometerAtInspection;
        this.conditionStatus = conditionStatus != null ? conditionStatus : ComponentConditionStatus.GOOD;
        this.notes = notes != null && !notes.isBlank() ? notes.trim() : null;
        this.inspectionCost = inspectionCost != null ? inspectionCost : BigDecimal.ZERO;
        this.createdByUserId = createdByUserId;
    }

    UUID getId() {
        return id;
    }

    UUID getComponentId() {
        return componentId;
    }

    UUID getVehicleId() {
        return vehicleId;
    }

    LocalDate getInspectedDate() {
        return inspectedDate;
    }

    Long getOdometerAtInspection() {
        return odometerAtInspection;
    }

    ComponentConditionStatus getConditionStatus() {
        return conditionStatus;
    }

    String getNotes() {
        return notes;
    }

    BigDecimal getInspectionCost() {
        return inspectionCost;
    }

    UUID getCreatedByUserId() {
        return createdByUserId;
    }

    Instant getCreatedAt() {
        return createdAt;
    }
}
