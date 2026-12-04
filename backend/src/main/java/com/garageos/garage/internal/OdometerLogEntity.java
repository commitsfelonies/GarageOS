package com.garageos.garage.internal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "odometer_logs")
class OdometerLogEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "vehicle_id", nullable = false)
    private UUID vehicleId;

    @Column(name = "reading_value", nullable = false)
    private long readingValue;

    @Column(name = "source_type", nullable = false, length = 30)
    private String sourceType;

    @Column(name = "source_ref_id")
    private UUID sourceRefId;

    @Column(name = "recorded_by_user_id")
    private UUID recordedByUserId;

    @Column(name = "recorded_at", nullable = false)
    private Instant recordedAt = Instant.now();

    @Column(length = 500)
    private String notes;

    @Column(name = "anomaly_flag", nullable = false)
    private boolean anomalyFlag = false;

    @Column(name = "anomaly_reason", length = 255)
    private String anomalyReason;

    protected OdometerLogEntity() {
    }

    OdometerLogEntity(
        UUID vehicleId,
        long readingValue,
        String sourceType,
        UUID sourceRefId,
        UUID recordedByUserId,
        Instant recordedAt
    ) {
        this(vehicleId, readingValue, sourceType, sourceRefId, recordedByUserId, recordedAt, null, false, null);
    }

    OdometerLogEntity(
        UUID vehicleId,
        long readingValue,
        String sourceType,
        UUID sourceRefId,
        UUID recordedByUserId,
        Instant recordedAt,
        String notes,
        boolean anomalyFlag,
        String anomalyReason
    ) {
        this.vehicleId = vehicleId;
        this.readingValue = readingValue;
        this.sourceType = sourceType;
        this.sourceRefId = sourceRefId;
        this.recordedByUserId = recordedByUserId;
        this.recordedAt = recordedAt != null ? recordedAt : Instant.now();
        this.notes = notes != null && !notes.isBlank() ? notes.trim() : null;
        this.anomalyFlag = anomalyFlag;
        this.anomalyReason = anomalyReason != null && !anomalyReason.isBlank() ? anomalyReason.trim() : null;
    }

    UUID getId() {
        return id;
    }

    UUID getVehicleId() {
        return vehicleId;
    }

    long getReadingValue() {
        return readingValue;
    }

    String getSourceType() {
        return sourceType;
    }

    UUID getSourceRefId() {
        return sourceRefId;
    }

    UUID getRecordedByUserId() {
        return recordedByUserId;
    }

    Instant getRecordedAt() {
        return recordedAt;
    }

    String getNotes() {
        return notes;
    }

    boolean isAnomalyFlag() {
        return anomalyFlag;
    }

    String getAnomalyReason() {
        return anomalyReason;
    }
}
