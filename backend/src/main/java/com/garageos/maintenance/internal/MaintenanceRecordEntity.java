package com.garageos.maintenance.internal;

import com.garageos.maintenance.MaintenanceCategory;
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
@Table(name = "maintenance_records")
class MaintenanceRecordEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "vehicle_id", nullable = false)
    private UUID vehicleId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40)
    private MaintenanceCategory category;

    @Column(nullable = false, length = 150)
    private String title;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(name = "service_date", nullable = false)
    private LocalDate serviceDate;

    @Column(name = "odometer_at_service")
    private Long odometerAtService;

    @Column(name = "provider_name", length = 150)
    private String providerName;

    @Column(name = "provider_location", length = 255)
    private String providerLocation;

    @Column(name = "total_cost", nullable = false, precision = 12, scale = 2)
    private BigDecimal totalCost = BigDecimal.ZERO;

    @Column(name = "invoice_doc_id")
    private UUID invoiceDocId;

    @Column(name = "next_due_date")
    private LocalDate nextDueDate;

    @Column(name = "next_due_odometer")
    private Long nextDueOdometer;

    @Column(name = "created_by_user_id")
    private UUID createdByUserId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    protected MaintenanceRecordEntity() {
    }

    MaintenanceRecordEntity(
        UUID vehicleId,
        MaintenanceCategory category,
        String title,
        String description,
        LocalDate serviceDate,
        Long odometerAtService,
        String providerName,
        String providerLocation,
        BigDecimal totalCost,
        UUID invoiceDocId,
        LocalDate nextDueDate,
        Long nextDueOdometer,
        UUID createdByUserId
    ) {
        this.vehicleId = vehicleId;
        this.category = category;
        this.title = title.trim();
        this.description = trimOrNull(description);
        this.serviceDate = serviceDate;
        this.odometerAtService = odometerAtService;
        this.providerName = trimOrNull(providerName);
        this.providerLocation = trimOrNull(providerLocation);
        this.totalCost = totalCost != null ? totalCost : BigDecimal.ZERO;
        this.invoiceDocId = invoiceDocId;
        this.nextDueDate = nextDueDate;
        this.nextDueOdometer = nextDueOdometer;
        this.createdByUserId = createdByUserId;
    }

    void update(
        MaintenanceCategory category,
        String title,
        String description,
        LocalDate serviceDate,
        Long odometerAtService,
        String providerName,
        String providerLocation,
        BigDecimal totalCost,
        UUID invoiceDocId,
        LocalDate nextDueDate,
        Long nextDueOdometer
    ) {
        this.category = category;
        this.title = title.trim();
        this.description = trimOrNull(description);
        this.serviceDate = serviceDate;
        this.odometerAtService = odometerAtService;
        this.providerName = trimOrNull(providerName);
        this.providerLocation = trimOrNull(providerLocation);
        this.totalCost = totalCost != null ? totalCost : BigDecimal.ZERO;
        this.invoiceDocId = invoiceDocId;
        this.nextDueDate = nextDueDate;
        this.nextDueOdometer = nextDueOdometer;
    }

    private static String trimOrNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }

    UUID getId() {
        return id;
    }

    UUID getVehicleId() {
        return vehicleId;
    }

    MaintenanceCategory getCategory() {
        return category;
    }

    String getTitle() {
        return title;
    }

    String getDescription() {
        return description;
    }

    LocalDate getServiceDate() {
        return serviceDate;
    }

    Long getOdometerAtService() {
        return odometerAtService;
    }

    String getProviderName() {
        return providerName;
    }

    String getProviderLocation() {
        return providerLocation;
    }

    BigDecimal getTotalCost() {
        return totalCost;
    }

    UUID getInvoiceDocId() {
        return invoiceDocId;
    }

    LocalDate getNextDueDate() {
        return nextDueDate;
    }

    Long getNextDueOdometer() {
        return nextDueOdometer;
    }

    UUID getCreatedByUserId() {
        return createdByUserId;
    }

    Instant getCreatedAt() {
        return createdAt;
    }
}
