package com.garageos.maintenance.internal;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

interface MaintenanceRecordRepository extends JpaRepository<MaintenanceRecordEntity, UUID> {

    List<MaintenanceRecordEntity> findAllByVehicleIdOrderByServiceDateDescCreatedAtDesc(UUID vehicleId);

    Optional<MaintenanceRecordEntity> findByIdAndVehicleId(UUID id, UUID vehicleId);
}
