package com.garageos.garage.internal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "vehicle_assignments")
class VehicleAssignmentEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "vehicle_id", nullable = false)
    private UUID vehicleId;

    @Column(name = "assigned_user_id", nullable = false)
    private UUID assignedUserId;

    @Column(name = "assigned_from", nullable = false)
    private LocalDate assignedFrom;

    @Column(name = "assigned_to")
    private LocalDate assignedTo;

    @Column(columnDefinition = "TEXT")
    private String notes;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    protected VehicleAssignmentEntity() {
    }

    VehicleAssignmentEntity(
        UUID vehicleId,
        UUID assignedUserId,
        LocalDate assignedFrom,
        String notes
    ) {
        this.vehicleId = vehicleId;
        this.assignedUserId = assignedUserId;
        this.assignedFrom = assignedFrom != null ? assignedFrom : LocalDate.now();
        this.notes = notes != null && !notes.isBlank() ? notes.trim() : null;
    }

    void close(LocalDate endDate) {
        this.assignedTo = endDate != null ? endDate : LocalDate.now();
    }

    UUID getId() {
        return id;
    }

    UUID getVehicleId() {
        return vehicleId;
    }

    UUID getAssignedUserId() {
        return assignedUserId;
    }

    LocalDate getAssignedFrom() {
        return assignedFrom;
    }

    LocalDate getAssignedTo() {
        return assignedTo;
    }

    String getNotes() {
        return notes;
    }

    Instant getCreatedAt() {
        return createdAt;
    }
}
