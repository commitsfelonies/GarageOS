package com.garageos.obd.internal;

import com.garageos.obd.ObdAdapterType;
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
import java.util.UUID;

@Entity
@Table(name = "obd_telemetry_snapshots")
class ObdTelemetryEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "vehicle_id", nullable = false)
    private UUID vehicleId;

    @Enumerated(EnumType.STRING)
    @Column(name = "source_adapter", nullable = false, length = 30)
    private ObdAdapterType sourceAdapter;

    @Column(name = "captured_at", nullable = false)
    private Instant capturedAt;

    private Integer rpm;

    @Column(name = "coolant_temp_c")
    private Integer coolantTempC;

    @Column(name = "battery_voltage", precision = 5, scale = 2)
    private BigDecimal batteryVoltage;

    @Column(name = "engine_load_pct")
    private Integer engineLoadPct;

    @Column(name = "speed_kmh")
    private Integer speedKmh;

    @Column(name = "odometer_km")
    private Long odometerKm;

    @Column(name = "dtc_codes_json", columnDefinition = "TEXT")
    private String dtcCodesJson;

    @Column(length = 1000)
    private String notes;

    @Column(name = "created_by_user_id")
    private UUID createdByUserId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    protected ObdTelemetryEntity() {
    }

    ObdTelemetryEntity(
        UUID vehicleId,
        ObdAdapterType sourceAdapter,
        Instant capturedAt,
        Integer rpm,
        Integer coolantTempC,
        BigDecimal batteryVoltage,
        Integer engineLoadPct,
        Integer speedKmh,
        Long odometerKm,
        String dtcCodesJson,
        String notes,
        UUID createdByUserId
    ) {
        this.vehicleId = vehicleId;
        this.sourceAdapter = sourceAdapter;
        this.capturedAt = capturedAt;
        this.rpm = rpm;
        this.coolantTempC = coolantTempC;
        this.batteryVoltage = batteryVoltage;
        this.engineLoadPct = engineLoadPct;
        this.speedKmh = speedKmh;
        this.odometerKm = odometerKm;
        this.dtcCodesJson = dtcCodesJson;
        this.notes = notes;
        this.createdByUserId = createdByUserId;
    }

    UUID getId() {
        return id;
    }

    UUID getVehicleId() {
        return vehicleId;
    }

    ObdAdapterType getSourceAdapter() {
        return sourceAdapter;
    }

    Instant getCapturedAt() {
        return capturedAt;
    }

    Integer getRpm() {
        return rpm;
    }

    Integer getCoolantTempC() {
        return coolantTempC;
    }

    BigDecimal getBatteryVoltage() {
        return batteryVoltage;
    }

    Integer getEngineLoadPct() {
        return engineLoadPct;
    }

    Integer getSpeedKmh() {
        return speedKmh;
    }

    Long getOdometerKm() {
        return odometerKm;
    }

    String getDtcCodesJson() {
        return dtcCodesJson;
    }

    String getNotes() {
        return notes;
    }

    Instant getCreatedAt() {
        return createdAt;
    }
}
