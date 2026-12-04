package com.garageos.fuel.internal;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

interface FuelLogRepository extends JpaRepository<FuelLogEntity, UUID> {

    List<FuelLogEntity> findAllByVehicleIdOrderByFueledAtAscOdometerReadingAscCreatedAtAsc(UUID vehicleId);

    List<FuelLogEntity> findAllByVehicleIdOrderByFueledAtDescOdometerReadingDescCreatedAtDesc(UUID vehicleId);

    Optional<FuelLogEntity> findByIdAndVehicleId(UUID id, UUID vehicleId);
}
