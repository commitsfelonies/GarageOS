package com.garageos.fuel;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface FuelReadApi {

    BigDecimal getAverageEfficiencyForVehicle(UUID vehicleId);

    FuelIntelligenceSummary getFuelIntelligenceSummary(UUID vehicleId);

    List<FuelLogExportRecord> listFuelLogsForExport(UUID vehicleId);

    record FuelIntelligenceSummary(
        BigDecimal averageEfficiency,
        BigDecimal latestEfficiency,
        int anomalyCount,
        String latestAnomalyMessage
    ) {
    }

    record FuelLogExportRecord(
        UUID id,
        UUID vehicleId,
        long odometerReading,
        BigDecimal quantity,
        BigDecimal unitPrice,
        BigDecimal totalAmount,
        boolean isFullTank,
        String fuelGrade,
        String stationName,
        BigDecimal calculatedEfficiency,
        Instant fueledAt,
        String notes
    ) {
    }
}
