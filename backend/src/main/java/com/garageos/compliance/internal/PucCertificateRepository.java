package com.garageos.compliance.internal;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

interface PucCertificateRepository extends JpaRepository<PucCertificateEntity, UUID> {

    List<PucCertificateEntity> findAllByVehicleIdOrderByExpiryDateDescCreatedAtDesc(UUID vehicleId);

    Optional<PucCertificateEntity> findByIdAndVehicleId(UUID id, UUID vehicleId);
}
