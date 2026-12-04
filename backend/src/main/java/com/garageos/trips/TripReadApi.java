package com.garageos.trips;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public interface TripReadApi {

    Map<UUID, VehicleTripStats> summarizeTripsByVehicleIds(Collection<UUID> vehicleIds);

    List<TripExportRecord> listTripsForExport(UUID vehicleId);

    record VehicleTripStats(
        UUID vehicleId,
        int tripCount,
        long totalTripDistance,
        BigDecimal totalTripFuelCost,
        BigDecimal totalTripOtherExpense
    ) {
    }

    record TripExportRecord(
        UUID id,
        UUID vehicleId,
        TripPurpose purpose,
        String origin,
        String destination,
        LocalDate tripDate,
        long startOdometer,
        Long endOdometer,
        long distanceKm,
        BigDecimal fuelCost,
        BigDecimal otherTripExpense,
        String notes
    ) {
    }
}
