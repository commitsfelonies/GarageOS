package com.garageos.compliance.internal;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

interface InsurancePolicyRepository extends JpaRepository<InsurancePolicyEntity, UUID> {

    List<InsurancePolicyEntity> findAllByVehicleIdOrderByExpiryDateDescCreatedAtDesc(UUID vehicleId);

    Optional<InsurancePolicyEntity> findByIdAndVehicleId(UUID id, UUID vehicleId);
}
