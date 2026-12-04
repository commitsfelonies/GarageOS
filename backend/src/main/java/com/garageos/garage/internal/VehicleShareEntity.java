package com.garageos.garage.internal;

import com.garageos.garage.VehicleShareAccessLevel;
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
@Table(name = "vehicle_member_shares")
class VehicleShareEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "vehicle_id", nullable = false)
    private UUID vehicleId;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Enumerated(EnumType.STRING)
    @Column(name = "access_level", nullable = false, length = 20)
    private VehicleShareAccessLevel accessLevel;

    @Column(name = "granted_by_user_id")
    private UUID grantedByUserId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    protected VehicleShareEntity() {
    }

    VehicleShareEntity(
        UUID vehicleId,
        UUID userId,
        VehicleShareAccessLevel accessLevel,
        UUID grantedByUserId
    ) {
        this.vehicleId = vehicleId;
        this.userId = userId;
        this.accessLevel = accessLevel;
        this.grantedByUserId = grantedByUserId;
    }

    void updateAccessLevel(VehicleShareAccessLevel accessLevel, UUID grantedByUserId) {
        this.accessLevel = accessLevel;
        this.grantedByUserId = grantedByUserId;
    }

    UUID getId() {
        return id;
    }

    UUID getVehicleId() {
        return vehicleId;
    }

    UUID getUserId() {
        return userId;
    }

    VehicleShareAccessLevel getAccessLevel() {
        return accessLevel;
    }

    UUID getGrantedByUserId() {
        return grantedByUserId;
    }

    Instant getCreatedAt() {
        return createdAt;
    }
}
