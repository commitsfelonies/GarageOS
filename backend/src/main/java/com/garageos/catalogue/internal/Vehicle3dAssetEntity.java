package com.garageos.catalogue.internal;

import com.garageos.catalogue.AssetAvailabilityStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "vehicle_3d_assets")
class Vehicle3dAssetEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "catalogue_model_id", nullable = false)
    private UUID catalogueModelId;

    @Column(nullable = false, length = 100)
    private String generation;

    @Column(name = "model_year_compatibility", length = 50)
    private String modelYearCompatibility;

    @Column(name = "asset_location", length = 500)
    private String assetLocation;

    @Column(name = "file_format", nullable = false, length = 20)
    private String fileFormat = "GLB";

    @Column(name = "compression_codec", length = 30)
    private String compressionCodec = "DRACO";

    @Column(name = "license_type", nullable = false, length = 60)
    private String licenseType;

    @Column(name = "license_info", length = 500)
    private String licenseInfo;

    @Enumerated(EnumType.STRING)
    @Column(name = "availability_status", nullable = false, length = 30)
    private AssetAvailabilityStatus availabilityStatus;

    @Column(name = "quality_status", nullable = false, length = 30)
    private String qualityStatus = "PRODUCTION_READY";

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    protected Vehicle3dAssetEntity() {
    }

    Vehicle3dAssetEntity(
        UUID catalogueModelId,
        String generation,
        String modelYearCompatibility,
        String assetLocation,
        String fileFormat,
        String compressionCodec,
        String licenseType,
        String licenseInfo,
        AssetAvailabilityStatus availabilityStatus,
        String qualityStatus
    ) {
        this.catalogueModelId = catalogueModelId;
        this.generation = generation;
        this.modelYearCompatibility = modelYearCompatibility;
        this.assetLocation = assetLocation;
        this.fileFormat = fileFormat != null ? fileFormat : "GLB";
        this.compressionCodec = compressionCodec != null ? compressionCodec : "DRACO";
        this.licenseType = licenseType;
        this.licenseInfo = licenseInfo;
        this.availabilityStatus = availabilityStatus;
        this.qualityStatus = qualityStatus != null ? qualityStatus : "PRODUCTION_READY";
    }

    UUID getId() {
        return id;
    }

    UUID getCatalogueModelId() {
        return catalogueModelId;
    }

    String getGeneration() {
        return generation;
    }

    String getModelYearCompatibility() {
        return modelYearCompatibility;
    }

    String getAssetLocation() {
        return assetLocation;
    }

    String getFileFormat() {
        return fileFormat;
    }

    String getCompressionCodec() {
        return compressionCodec;
    }

    String getLicenseType() {
        return licenseType;
    }

    String getLicenseInfo() {
        return licenseInfo;
    }

    AssetAvailabilityStatus getAvailabilityStatus() {
        return availabilityStatus;
    }

    String getQualityStatus() {
        return qualityStatus;
    }
}
