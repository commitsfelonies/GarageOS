package com.garageos.garage;

import com.garageos.identity.AccessLevel;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface VehicleAccessApi {

    Optional<UUID> findAccountIdForVehicle(UUID vehicleId);

    boolean hasVehicleAccess(UUID userId, UUID vehicleId, AccessLevel level);

    void attachPrimaryPhoto(UUID vehicleId, UUID documentId);

    void syncOdometerFromSource(
        UUID vehicleId,
        long readingValue,
        String sourceType,
        UUID sourceRefId,
        UUID actorUserId,
        Instant recordedAt
    );

    Optional<VehicleSummary> findVehicleSummary(UUID vehicleId);

    Optional<VehicleSpecs> findVehicleSpecs(UUID vehicleId);

    List<VehicleSummary> findActiveVehiclesByAccount(UUID accountId);

    long findTrackedDistance(UUID vehicleId);

    List<OdometerPoint> listOdometerTimeline(UUID vehicleId);

    Optional<ValuationSnapshot> findLatestValuation(UUID vehicleId);

    record OdometerPoint(long readingValue, Instant recordedAt, String sourceType) {
    }

    record ValuationSnapshot(
        BigDecimal estimatedValue,
        LocalDate valuationDate,
        ValuationSource valuationSource
    ) {
    }

    record VehicleSummary(
        UUID id,
        UUID accountId,
        String displayName,
        String registrationNumber,
        long currentOdometer,
        LocalDate purchaseDate,
        BigDecimal purchasePrice,
        UUID assignedUserId,
        String assignedUserName
    ) {
    }

    record VehicleSpecs(
        UUID id,
        UUID accountId,
        VehicleType vehicleType,
        String manufacturer,
        String model,
        int manufacturingYear,
        FuelType fuelType,
        TransmissionType transmission,
        long currentOdometer
    ) {
    }
}
