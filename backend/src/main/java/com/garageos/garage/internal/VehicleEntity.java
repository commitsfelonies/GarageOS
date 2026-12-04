package com.garageos.garage.internal;

import com.garageos.garage.FuelType;
import com.garageos.garage.TransmissionType;
import com.garageos.garage.VehicleStatus;
import com.garageos.garage.VehicleType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "vehicles")
class VehicleEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "account_id", nullable = false)
    private UUID accountId;

    @Enumerated(EnumType.STRING)
    @Column(name = "vehicle_type", nullable = false, length = 30)
    private VehicleType vehicleType;

    @Column(length = 100)
    private String nickname;

    @Column(nullable = false, length = 100)
    private String manufacturer;

    @Column(nullable = false, length = 100)
    private String model;

    @Column(length = 100)
    private String variant;

    @Column(name = "manufacturing_year", nullable = false)
    private int manufacturingYear;

    @Enumerated(EnumType.STRING)
    @Column(name = "fuel_type", nullable = false, length = 30)
    private FuelType fuelType;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private TransmissionType transmission;

    @Column(name = "registration_number", nullable = false, length = 40)
    private String registrationNumber;

    @Column(length = 50)
    private String vin;

    @Column(name = "current_odometer", nullable = false)
    private long currentOdometer = 0L;

    @Column(name = "purchase_date")
    private LocalDate purchaseDate;

    @Column(name = "purchase_price", precision = 14, scale = 2)
    private BigDecimal purchasePrice;

    @Column(name = "primary_photo_doc_id")
    private UUID primaryPhotoDocId;

    @Column(name = "catalogue_model_id")
    private UUID catalogueModelId;

    @Column(length = 100)
    private String generation;

    @Column(name = "body_style", length = 30)
    private String bodyStyle;

    @Column(name = "exterior_color", length = 60)
    private String exteriorColor;

    @Column(name = "rto_state", length = 80)
    private String rtoState;

    @Column(name = "rto_office", length = 120)
    private String rtoOffice;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private VehicleStatus status = VehicleStatus.ACTIVE;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    protected VehicleEntity() {
    }

    VehicleEntity(
        UUID accountId,
        VehicleType vehicleType,
        String nickname,
        String manufacturer,
        String model,
        String variant,
        int manufacturingYear,
        FuelType fuelType,
        TransmissionType transmission,
        String registrationNumber,
        String vin,
        long currentOdometer,
        LocalDate purchaseDate,
        BigDecimal purchasePrice
    ) {
        this.accountId = accountId;
        this.vehicleType = vehicleType;
        this.nickname = trimOrNull(nickname);
        this.manufacturer = manufacturer.trim();
        this.model = model.trim();
        this.variant = trimOrNull(variant);
        this.manufacturingYear = manufacturingYear;
        this.fuelType = fuelType;
        this.transmission = transmission;
        this.registrationNumber = registrationNumber.trim().toUpperCase();
        this.vin = trimOrNull(vin) != null ? vin.trim().toUpperCase() : null;
        this.currentOdometer = currentOdometer;
        this.purchaseDate = purchaseDate;
        this.purchasePrice = purchasePrice;
    }

    private static String trimOrNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }

    void updateDetails(
        VehicleType vehicleType,
        String nickname,
        String manufacturer,
        String model,
        String variant,
        int manufacturingYear,
        FuelType fuelType,
        TransmissionType transmission,
        String registrationNumber,
        String vin,
        LocalDate purchaseDate,
        BigDecimal purchasePrice,
        VehicleStatus status
    ) {
        this.vehicleType = vehicleType;
        this.nickname = trimOrNull(nickname);
        this.manufacturer = manufacturer.trim();
        this.model = model.trim();
        this.variant = trimOrNull(variant);
        this.manufacturingYear = manufacturingYear;
        this.fuelType = fuelType;
        this.transmission = transmission;
        this.registrationNumber = registrationNumber.trim().toUpperCase();
        this.vin = trimOrNull(vin) != null ? vin.trim().toUpperCase() : null;
        this.purchaseDate = purchaseDate;
        this.purchasePrice = purchasePrice;
        if (status != null) {
            this.status = status;
        }
        this.updatedAt = Instant.now();
    }

    void updateOdometer(long reading) {
        this.currentOdometer = reading;
        this.updatedAt = Instant.now();
    }

    void setPrimaryPhotoDocId(UUID documentId) {
        this.primaryPhotoDocId = documentId;
        this.updatedAt = Instant.now();
    }

    void updateCatalogueAndRtoMetadata(
        UUID catalogueModelId,
        String generation,
        String bodyStyle,
        String exteriorColor,
        String rtoState,
        String rtoOffice
    ) {
        if (catalogueModelId != null) {
            this.catalogueModelId = catalogueModelId;
        }
        if (generation != null && !generation.isBlank()) {
            this.generation = generation.trim();
        }
        if (bodyStyle != null && !bodyStyle.isBlank()) {
            this.bodyStyle = bodyStyle.trim().toUpperCase();
        }
        if (exteriorColor != null && !exteriorColor.isBlank()) {
            this.exteriorColor = exteriorColor.trim();
        }
        this.rtoState = trimOrNull(rtoState);
        this.rtoOffice = trimOrNull(rtoOffice);
        this.updatedAt = Instant.now();
    }

    void archive() {
        this.status = VehicleStatus.ARCHIVED;
        this.updatedAt = Instant.now();
    }

    UUID getId() {
        return id;
    }

    UUID getAccountId() {
        return accountId;
    }

    VehicleType getVehicleType() {
        return vehicleType;
    }

    String getNickname() {
        return nickname;
    }

    String getManufacturer() {
        return manufacturer;
    }

    String getModel() {
        return model;
    }

    String getVariant() {
        return variant;
    }

    int getManufacturingYear() {
        return manufacturingYear;
    }

    FuelType getFuelType() {
        return fuelType;
    }

    TransmissionType getTransmission() {
        return transmission;
    }

    String getRegistrationNumber() {
        return registrationNumber;
    }

    String getVin() {
        return vin;
    }

    long getCurrentOdometer() {
        return currentOdometer;
    }

    LocalDate getPurchaseDate() {
        return purchaseDate;
    }

    BigDecimal getPurchasePrice() {
        return purchasePrice;
    }

    UUID getPrimaryPhotoDocId() {
        return primaryPhotoDocId;
    }

    UUID getCatalogueModelId() {
        return catalogueModelId;
    }

    String getGeneration() {
        return generation;
    }

    String getBodyStyle() {
        return bodyStyle;
    }

    String getExteriorColor() {
        return exteriorColor;
    }

    String getRtoState() {
        return rtoState;
    }

    String getRtoOffice() {
        return rtoOffice;
    }

    VehicleStatus getStatus() {
        return status;
    }

    Instant getCreatedAt() {
        return createdAt;
    }

    Instant getUpdatedAt() {
        return updatedAt;
    }
}
