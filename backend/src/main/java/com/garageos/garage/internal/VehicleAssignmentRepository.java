package com.garageos.garage.internal;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

interface VehicleAssignmentRepository extends JpaRepository<VehicleAssignmentEntity, UUID> {

    List<VehicleAssignmentEntity> findAllByVehicleIdOrderByAssignedFromDescCreatedAtDesc(UUID vehicleId);

    Optional<VehicleAssignmentEntity> findFirstByVehicleIdAndAssignedToIsNullOrderByAssignedFromDescCreatedAtDesc(
        UUID vehicleId
    );

    List<VehicleAssignmentEntity> findAllByVehicleIdInAndAssignedToIsNull(Collection<UUID> vehicleIds);
}
