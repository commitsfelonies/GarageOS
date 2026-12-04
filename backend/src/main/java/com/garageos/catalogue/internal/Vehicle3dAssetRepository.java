package com.garageos.catalogue.internal;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

interface Vehicle3dAssetRepository extends JpaRepository<Vehicle3dAssetEntity, UUID> {

    List<Vehicle3dAssetEntity> findByCatalogueModelId(UUID catalogueModelId);

    List<Vehicle3dAssetEntity> findByCatalogueModelIdIn(List<UUID> catalogueModelIds);
}
