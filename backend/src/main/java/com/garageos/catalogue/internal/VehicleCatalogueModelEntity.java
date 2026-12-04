package com.garageos.catalogue.internal;

import com.garageos.catalogue.BodyStyle;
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
@Table(name = "vehicle_catalogue_models")
class VehicleCatalogueModelEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, length = 100)
    private String manufacturer;

    @Column(nullable = false, length = 100)
    private String model;

    @Column(nullable = false, length = 100)
    private String generation;

    @Column(name = "year_from", nullable = false)
    private int yearFrom;

    @Column(name = "year_to")
    private Integer yearTo;

    @Column(name = "variants_json", nullable = false, columnDefinition = "TEXT")
    private String variantsJson;

    @Enumerated(EnumType.STRING)
    @Column(name = "body_style", nullable = false, length = 30)
    private BodyStyle bodyStyle;

    @Column(name = "vehicle_type", nullable = false, length = 30)
    private String vehicleType;

    @Column(name = "fuel_types_json", nullable = false, columnDefinition = "TEXT")
    private String fuelTypesJson;

    @Column(name = "transmissions_json", nullable = false, columnDefinition = "TEXT")
    private String transmissionsJson;

    @Column(name = "engine_specs", length = 255)
    private String engineSpecs;

    @Column(name = "exterior_colors_json", nullable = false, columnDefinition = "TEXT")
    private String exteriorColorsJson;

    @Column(name = "market_availability", nullable = false, length = 60)
    private String marketAvailability = "INDIA_AVAILABLE";

    @Column(name = "photo_url", length = 500)
    private String photoUrl;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    protected VehicleCatalogueModelEntity() {
    }

    VehicleCatalogueModelEntity(
        String manufacturer,
        String model,
        String generation,
        int yearFrom,
        Integer yearTo,
        String variantsJson,
        BodyStyle bodyStyle,
        String vehicleType,
        String fuelTypesJson,
        String transmissionsJson,
        String engineSpecs,
        String exteriorColorsJson,
        String marketAvailability,
        String photoUrl
    ) {
        this.manufacturer = manufacturer.trim();
        this.model = model.trim();
        this.generation = generation.trim();
        this.yearFrom = yearFrom;
        this.yearTo = yearTo;
        this.variantsJson = variantsJson;
        this.bodyStyle = bodyStyle;
        this.vehicleType = vehicleType;
        this.fuelTypesJson = fuelTypesJson;
        this.transmissionsJson = transmissionsJson;
        this.engineSpecs = engineSpecs;
        this.exteriorColorsJson = exteriorColorsJson;
        this.marketAvailability = marketAvailability != null ? marketAvailability : "INDIA_AVAILABLE";
        this.photoUrl = photoUrl;
    }

    UUID getId() {
        return id;
    }

    String getManufacturer() {
        return manufacturer;
    }

    String getModel() {
        return model;
    }

    String getGeneration() {
        return generation;
    }

    int getYearFrom() {
        return yearFrom;
    }

    Integer getYearTo() {
        return yearTo;
    }

    String getVariantsJson() {
        return variantsJson;
    }

    BodyStyle getBodyStyle() {
        return bodyStyle;
    }

    String getVehicleType() {
        return vehicleType;
    }

    String getFuelTypesJson() {
        return fuelTypesJson;
    }

    String getTransmissionsJson() {
        return transmissionsJson;
    }

    String getEngineSpecs() {
        return engineSpecs;
    }

    String getExteriorColorsJson() {
        return exteriorColorsJson;
    }

    String getMarketAvailability() {
        return marketAvailability;
    }

    String getPhotoUrl() {
        return photoUrl;
    }

    Instant getCreatedAt() {
        return createdAt;
    }
}
