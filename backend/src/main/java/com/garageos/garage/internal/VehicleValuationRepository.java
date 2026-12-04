package com.garageos.garage.internal;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

interface VehicleValuationRepository extends JpaRepository<VehicleValuationEntity, UUID> {

    List<VehicleValuationEntity> findAllByVehicleIdOrderByValuationDateDescCreatedAtDesc(UUID vehicleId);

    Optional<VehicleValuationEntity> findTopByVehicleIdOrderByValuationDateDescCreatedAtDesc(UUID vehicleId);
}
