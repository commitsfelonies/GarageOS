package com.garageos.obd.internal;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

interface ObdTelemetryRepository extends JpaRepository<ObdTelemetryEntity, UUID> {

    List<ObdTelemetryEntity> findAllByVehicleIdOrderByCapturedAtDescCreatedAtDesc(UUID vehicleId);

    Optional<ObdTelemetryEntity> findTopByVehicleIdOrderByCapturedAtDescCreatedAtDesc(UUID vehicleId);

    Optional<ObdTelemetryEntity> findByIdAndVehicleId(UUID id, UUID vehicleId);
}
