package com.garageos.garage.internal;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

interface EmergencyInfoRepository extends JpaRepository<EmergencyInfoEntity, UUID> {

    Optional<EmergencyInfoEntity> findByVehicleId(UUID vehicleId);
}
