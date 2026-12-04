package com.garageos.garage.internal;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

interface VehicleShareRepository extends JpaRepository<VehicleShareEntity, UUID> {

    List<VehicleShareEntity> findAllByVehicleIdOrderByCreatedAtAsc(UUID vehicleId);

    Optional<VehicleShareEntity> findByVehicleIdAndUserId(UUID vehicleId, UUID userId);

    List<VehicleShareEntity> findAllByUserIdAndVehicleIdIn(UUID userId, Collection<UUID> vehicleIds);
}
