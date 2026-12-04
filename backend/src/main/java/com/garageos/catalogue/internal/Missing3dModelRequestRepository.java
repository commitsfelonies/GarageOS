package com.garageos.catalogue.internal;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

interface Missing3dModelRequestRepository extends JpaRepository<Missing3dModelRequestEntity, UUID> {

    Optional<Missing3dModelRequestEntity> findByManufacturerIgnoreCaseAndModelIgnoreCaseAndGenerationIgnoreCase(
        String manufacturer,
        String model,
        String generation
    );

    List<Missing3dModelRequestEntity> findAllByOrderByRequestCountDescLastRequestedAtDesc();
}
