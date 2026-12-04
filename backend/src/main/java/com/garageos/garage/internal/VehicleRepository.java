package com.garageos.garage.internal;

import com.garageos.garage.VehicleStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

interface VehicleRepository extends JpaRepository<VehicleEntity, UUID> {

    List<VehicleEntity> findAllByAccountIdInAndStatusOrderByCreatedAtDesc(
        Collection<UUID> accountIds,
        VehicleStatus status
    );

    List<VehicleEntity> findAllByAccountIdInOrderByCreatedAtDesc(Collection<UUID> accountIds);

    List<VehicleEntity> findAllByAccountIdOrderByCreatedAtDesc(UUID accountId);

    List<VehicleEntity> findAllByAccountIdAndStatusOrderByCreatedAtDesc(UUID accountId, VehicleStatus status);
}
