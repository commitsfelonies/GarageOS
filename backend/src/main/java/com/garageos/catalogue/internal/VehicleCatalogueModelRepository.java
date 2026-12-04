package com.garageos.catalogue.internal;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

interface VehicleCatalogueModelRepository extends JpaRepository<VehicleCatalogueModelEntity, UUID> {

    List<VehicleCatalogueModelEntity> findAllByOrderByManufacturerAscModelAscYearFromDesc();

    @Query("SELECT DISTINCT m.manufacturer FROM VehicleCatalogueModelEntity m ORDER BY m.manufacturer ASC")
    List<String> findDistinctManufacturers();

    Optional<VehicleCatalogueModelEntity> findFirstByManufacturerIgnoreCaseAndModelIgnoreCaseOrderByYearFromDesc(
        String manufacturer,
        String model
    );

    Optional<VehicleCatalogueModelEntity> findByManufacturerIgnoreCaseAndModelIgnoreCaseAndGenerationIgnoreCase(
        String manufacturer,
        String model,
        String generation
    );
}
