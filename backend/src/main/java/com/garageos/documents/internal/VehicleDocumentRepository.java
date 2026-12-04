package com.garageos.documents.internal;

import com.garageos.documents.DocumentType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

interface VehicleDocumentRepository extends JpaRepository<VehicleDocumentEntity, UUID> {

    List<VehicleDocumentEntity> findAllByVehicleIdAndUploadStatusOrderByUploadedAtDesc(UUID vehicleId, String uploadStatus);

    List<VehicleDocumentEntity> findAllByVehicleIdAndDocTypeAndUploadStatusOrderByUploadedAtDesc(
        UUID vehicleId,
        DocumentType docType,
        String uploadStatus
    );

    Optional<VehicleDocumentEntity> findByIdAndVehicleId(UUID id, UUID vehicleId);
}
