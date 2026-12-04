package com.garageos.trips.internal;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

interface TripRepository extends JpaRepository<TripEntity, UUID> {

    List<TripEntity> findAllByVehicleIdOrderByTripDateDescCreatedAtDesc(UUID vehicleId);

    List<TripEntity> findAllByVehicleIdIn(Collection<UUID> vehicleIds);

    Optional<TripEntity> findByIdAndVehicleId(UUID id, UUID vehicleId);
}
