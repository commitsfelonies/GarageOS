package com.garageos.garage.internal;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

interface OdometerLogRepository extends JpaRepository<OdometerLogEntity, UUID> {

    List<OdometerLogEntity> findAllByVehicleIdOrderByRecordedAtDesc(UUID vehicleId);

    Optional<OdometerLogEntity> findTopByVehicleIdOrderByRecordedAtDesc(UUID vehicleId);
}
