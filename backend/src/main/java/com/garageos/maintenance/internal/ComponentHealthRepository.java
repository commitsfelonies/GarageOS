package com.garageos.maintenance.internal;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

interface ComponentHealthRepository extends JpaRepository<ComponentHealthEntity, UUID> {

    List<ComponentHealthEntity> findAllByVehicleIdOrderByUpdatedAtDesc(UUID vehicleId);

    Optional<ComponentHealthEntity> findByIdAndVehicleId(UUID id, UUID vehicleId);
}
