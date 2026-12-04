package com.garageos.maintenance.internal;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

interface ComponentInspectionRepository extends JpaRepository<ComponentInspectionEntity, UUID> {

    List<ComponentInspectionEntity> findAllByComponentIdAndVehicleIdOrderByInspectedDateDescCreatedAtDesc(
        UUID componentId,
        UUID vehicleId
    );
}
