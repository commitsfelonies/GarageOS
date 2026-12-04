package com.garageos.trips.internal;

import com.garageos.garage.VehicleAccessApi;
import com.garageos.shared.audit.AuditService;
import com.garageos.shared.web.DomainException;
import com.garageos.trips.TripChangedEvent;
import com.garageos.trips.TripPurpose;
import com.garageos.trips.TripReadApi;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
class TripService implements TripReadApi {

    private final TripRepository tripRepository;
    private final VehicleAccessApi vehicleAccessApi;
    private final ApplicationEventPublisher eventPublisher;
    private final AuditService auditService;

    TripService(
        TripRepository tripRepository,
        VehicleAccessApi vehicleAccessApi,
        ApplicationEventPublisher eventPublisher,
        AuditService auditService
    ) {
        this.tripRepository = tripRepository;
        this.vehicleAccessApi = vehicleAccessApi;
        this.eventPublisher = eventPublisher;
        this.auditService = auditService;
    }

    @Override
    public Map<UUID, VehicleTripStats> summarizeTripsByVehicleIds(Collection<UUID> vehicleIds) {
        if (vehicleIds == null || vehicleIds.isEmpty()) {
            return Collections.emptyMap();
        }
        Map<UUID, List<TripEntity>> byVehicle = tripRepository.findAllByVehicleIdIn(vehicleIds)
            .stream()
            .collect(Collectors.groupingBy(TripEntity::getVehicleId));

        Map<UUID, VehicleTripStats> summary = new LinkedHashMap<>();
        for (UUID vehicleId : vehicleIds) {
            List<TripEntity> trips = byVehicle.getOrDefault(vehicleId, List.of());
            long totalDist = trips.stream().mapToLong(TripEntity::getDistanceKm).sum();
            BigDecimal fuel = trips.stream().map(TripEntity::getFuelCost).reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal other = trips.stream().map(TripEntity::getOtherTripExpense).reduce(BigDecimal.ZERO, BigDecimal::add);
            summary.put(vehicleId, new VehicleTripStats(
                vehicleId,
                trips.size(),
                totalDist,
                fuel.setScale(2, RoundingMode.HALF_UP),
                other.setScale(2, RoundingMode.HALF_UP)
            ));
        }
        return summary;
    }

    @Override
    public List<TripExportRecord> listTripsForExport(UUID vehicleId) {
        return tripRepository.findAllByVehicleIdOrderByTripDateDescCreatedAtDesc(vehicleId)
            .stream()
            .map(e -> new TripExportRecord(
                e.getId(),
                e.getVehicleId(),
                e.getPurpose(),
                e.getOrigin(),
                e.getDestination(),
                e.getTripDate(),
                e.getStartOdometer(),
                e.getEndOdometer(),
                e.getDistanceKm(),
                e.getFuelCost(),
                e.getOtherTripExpense(),
                e.getNotes()
            ))
            .toList();
    }

    List<TripResponse> listTrips(UUID vehicleId) {
        return tripRepository.findAllByVehicleIdOrderByTripDateDescCreatedAtDesc(vehicleId)
            .stream()
            .map(TripResponse::from)
            .toList();
    }

    @Transactional
    TripResponse createTrip(UUID actorUserId, UUID vehicleId, CreateTripCommand cmd) {
        UUID accountId = vehicleAccessApi.findAccountIdForVehicle(vehicleId)
            .orElseThrow(() -> DomainException.notFound("Vehicle not found"));

        if (cmd.endOdometer() != null && cmd.endOdometer() < cmd.startOdometer()) {
            throw DomainException.badRequest("End odometer cannot be lower than start odometer");
        }

        long computedDistance = cmd.endOdometer() != null
            ? cmd.endOdometer() - cmd.startOdometer()
            : (cmd.distanceKm() != null ? cmd.distanceKm() : 0L);

        BigDecimal fuelCost = normalize(cmd.fuelCost());
        BigDecimal otherExpense = normalize(cmd.otherTripExpense());
        boolean syncOther = Boolean.TRUE.equals(cmd.recordOtherExpenseInLedger())
            && otherExpense.compareTo(BigDecimal.ZERO) > 0;

        TripEntity saved = tripRepository.save(new TripEntity(
            accountId,
            vehicleId,
            actorUserId,
            cmd.purpose(),
            cmd.origin(),
            cmd.destination(),
            cmd.tripDate(),
            cmd.startOdometer(),
            cmd.endOdometer(),
            computedDistance,
            fuelCost,
            otherExpense,
            syncOther,
            cmd.notes(),
            actorUserId
        ));

        if (saved.getEndOdometer() != null) {
            vehicleAccessApi.syncOdometerFromSource(
                vehicleId,
                saved.getEndOdometer(),
                "TRIP",
                saved.getId(),
                actorUserId,
                saved.getTripDate().atStartOfDay().toInstant(ZoneOffset.UTC)
            );
        }

        if (syncOther) {
            eventPublisher.publishEvent(new TripChangedEvent(
                TripChangedEvent.ChangeAction.CREATED,
                saved.getId(),
                accountId,
                vehicleId,
                "Trip · " + saved.getOrigin() + " → " + saved.getDestination(),
                otherExpense,
                saved.getTripDate(),
                true,
                actorUserId
            ));
        }

        if (auditService != null) {
            auditService.record(
                accountId,
                actorUserId,
                "VEHICLE_TRIP",
                saved.getId(),
                "TRIP_LOGGED",
                "{\"distanceKm\":" + saved.getDistanceKm() + "}"
            );
        }

        return TripResponse.from(saved);
    }

    @Transactional
    void deleteTrip(UUID actorUserId, UUID vehicleId, UUID tripId) {
        TripEntity existing = tripRepository.findByIdAndVehicleId(tripId, vehicleId)
            .orElseThrow(() -> DomainException.notFound("Trip not found"));

        tripRepository.delete(existing);

        if (existing.isRecordOtherExpenseInLedger()) {
            eventPublisher.publishEvent(new TripChangedEvent(
                TripChangedEvent.ChangeAction.DELETED,
                tripId,
                existing.getAccountId(),
                vehicleId,
                "Trip · " + existing.getOrigin(),
                existing.getOtherTripExpense(),
                existing.getTripDate(),
                true,
                actorUserId
            ));
        }

        if (auditService != null) {
            auditService.record(existing.getAccountId(), actorUserId, "VEHICLE_TRIP", tripId, "TRIP_DELETED", null);
        }
    }

    private static BigDecimal normalize(BigDecimal val) {
        return val != null
            ? val.setScale(2, RoundingMode.HALF_UP)
            : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    }

    record CreateTripCommand(
        TripPurpose purpose,
        String origin,
        String destination,
        LocalDate tripDate,
        long startOdometer,
        Long endOdometer,
        Long distanceKm,
        BigDecimal fuelCost,
        BigDecimal otherTripExpense,
        Boolean recordOtherExpenseInLedger,
        String notes
    ) {
    }

    record TripResponse(
        UUID id,
        UUID accountId,
        UUID vehicleId,
        UUID driverUserId,
        TripPurpose purpose,
        String origin,
        String destination,
        LocalDate tripDate,
        long startOdometer,
        Long endOdometer,
        long distanceKm,
        BigDecimal fuelCost,
        BigDecimal otherTripExpense,
        boolean recordOtherExpenseInLedger,
        String notes,
        Instant createdAt
    ) {
        static TripResponse from(TripEntity e) {
            return new TripResponse(
                e.getId(),
                e.getAccountId(),
                e.getVehicleId(),
                e.getDriverUserId(),
                e.getPurpose(),
                e.getOrigin(),
                e.getDestination(),
                e.getTripDate(),
                e.getStartOdometer(),
                e.getEndOdometer(),
                e.getDistanceKm(),
                e.getFuelCost(),
                e.getOtherTripExpense(),
                e.isRecordOtherExpenseInLedger(),
                e.getNotes(),
                e.getCreatedAt()
            );
        }
    }
}
