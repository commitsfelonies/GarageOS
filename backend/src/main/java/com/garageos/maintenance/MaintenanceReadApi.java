package com.garageos.maintenance;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface MaintenanceReadApi {

    VehicleMaintenanceSnapshot getVehicleMaintenanceSnapshot(UUID vehicleId);

    List<MaintenanceExportRecord> listMaintenanceForExport(UUID vehicleId);

    record ComponentSummary(
        UUID id,
        ComponentType componentType,
        String brandModel,
        LocalDate installedDate,
        Long installedOdometer,
        ComponentConditionStatus conditionStatus,
        LocalDate warrantyExpiryDate,
        Long expectedIntervalKm,
        Integer expectedIntervalMonths,
        LocalDate lastInspectedDate
    ) {
    }

    record VehicleMaintenanceSnapshot(
        UUID vehicleId,
        int recordCount,
        LocalDate lastServiceDate,
        BigDecimal totalSpend,
        List<ComponentSummary> components
    ) {
    }

    record MaintenanceExportRecord(
        UUID id,
        UUID vehicleId,
        MaintenanceCategory category,
        String title,
        String description,
        LocalDate serviceDate,
        Long odometerAtService,
        String providerName,
        BigDecimal totalCost,
        LocalDate nextDueDate,
        Long nextDueOdometer
    ) {
    }
}
