package com.garageos.obd;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ObdReadApi {

    Optional<ObdSnapshotSummary> getLatestSnapshotSummary(UUID vehicleId);

    List<ObdExportRecord> listSnapshotsForExport(UUID vehicleId);

    record ObdSnapshotSummary(
        UUID snapshotId,
        Instant capturedAt,
        Integer rpm,
        Integer coolantTempC,
        BigDecimal batteryVoltage,
        Integer engineLoadPct,
        Long odometerKm,
        List<String> dtcCodes
    ) {
    }

    record ObdExportRecord(
        UUID id,
        UUID vehicleId,
        ObdAdapterType sourceAdapter,
        Instant capturedAt,
        Integer rpm,
        Integer coolantTempC,
        BigDecimal batteryVoltage,
        Integer engineLoadPct,
        Integer speedKmh,
        Long odometerKm,
        List<String> dtcCodes,
        String notes
    ) {
    }
}
