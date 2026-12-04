package com.garageos.maintenance.internal;

import com.garageos.maintenance.ComponentConditionStatus;
import com.garageos.maintenance.ComponentType;
import com.garageos.maintenance.MaintenanceCategory;
import com.garageos.shared.security.SecurityUtils;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/vehicles/{vehicleId}")
class MaintenanceController {

    private final MaintenanceService maintenanceService;

    MaintenanceController(MaintenanceService maintenanceService) {
        this.maintenanceService = maintenanceService;
    }

    @GetMapping("/maintenance-records")
    @PreAuthorize("@vehicleGuard.canAccess(#vehicleId, 'READ')")
    List<MaintenanceService.MaintenanceRecordResponse> listMaintenanceRecords(@PathVariable UUID vehicleId) {
        return maintenanceService.listMaintenanceRecords(vehicleId);
    }

    @PostMapping("/maintenance-records")
    @PreAuthorize("@vehicleGuard.canAccess(#vehicleId, 'WRITE')")
    ResponseEntity<MaintenanceService.MaintenanceRecordResponse> createMaintenanceRecord(
        @PathVariable UUID vehicleId,
        @Valid @RequestBody UpsertMaintenanceRequest request
    ) {
        MaintenanceService.MaintenanceRecordResponse created = maintenanceService.createMaintenanceRecord(
            SecurityUtils.requireCurrentUserId(),
            vehicleId,
            toCommand(request)
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PatchMapping("/maintenance-records/{recordId}")
    @PreAuthorize("@vehicleGuard.canAccess(#vehicleId, 'WRITE')")
    MaintenanceService.MaintenanceRecordResponse updateMaintenanceRecord(
        @PathVariable UUID vehicleId,
        @PathVariable UUID recordId,
        @Valid @RequestBody UpsertMaintenanceRequest request
    ) {
        return maintenanceService.updateMaintenanceRecord(
            SecurityUtils.requireCurrentUserId(),
            vehicleId,
            recordId,
            toCommand(request)
        );
    }

    @DeleteMapping("/maintenance-records/{recordId}")
    @PreAuthorize("@vehicleGuard.canAccess(#vehicleId, 'WRITE')")
    ResponseEntity<Void> deleteMaintenanceRecord(
        @PathVariable UUID vehicleId,
        @PathVariable UUID recordId
    ) {
        maintenanceService.deleteMaintenanceRecord(
            SecurityUtils.requireCurrentUserId(),
            vehicleId,
            recordId
        );
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/component-health")
    @PreAuthorize("@vehicleGuard.canAccess(#vehicleId, 'READ')")
    List<MaintenanceService.ComponentHealthResponse> listComponentHealth(@PathVariable UUID vehicleId) {
        return maintenanceService.listComponentHealth(vehicleId);
    }

    @PostMapping("/component-health")
    @PreAuthorize("@vehicleGuard.canAccess(#vehicleId, 'WRITE')")
    ResponseEntity<MaintenanceService.ComponentHealthResponse> createComponentHealth(
        @PathVariable UUID vehicleId,
        @Valid @RequestBody UpsertComponentHealthRequest request
    ) {
        MaintenanceService.ComponentHealthResponse created = maintenanceService.createComponentHealth(
            SecurityUtils.requireCurrentUserId(),
            vehicleId,
            toCommand(request)
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PatchMapping("/component-health/{componentId}")
    @PreAuthorize("@vehicleGuard.canAccess(#vehicleId, 'WRITE')")
    MaintenanceService.ComponentHealthResponse updateComponentHealth(
        @PathVariable UUID vehicleId,
        @PathVariable UUID componentId,
        @Valid @RequestBody UpsertComponentHealthRequest request
    ) {
        return maintenanceService.updateComponentHealth(
            SecurityUtils.requireCurrentUserId(),
            vehicleId,
            componentId,
            toCommand(request)
        );
    }

    @DeleteMapping("/component-health/{componentId}")
    @PreAuthorize("@vehicleGuard.canAccess(#vehicleId, 'WRITE')")
    ResponseEntity<Void> deleteComponentHealth(
        @PathVariable UUID vehicleId,
        @PathVariable UUID componentId
    ) {
        maintenanceService.deleteComponentHealth(vehicleId, componentId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/component-health/{componentId}/inspections")
    @PreAuthorize("@vehicleGuard.canAccess(#vehicleId, 'READ')")
    List<MaintenanceService.ComponentInspectionResponse> listComponentInspections(
        @PathVariable UUID vehicleId,
        @PathVariable UUID componentId
    ) {
        return maintenanceService.listComponentInspections(vehicleId, componentId);
    }

    @PostMapping("/component-health/{componentId}/inspections")
    @PreAuthorize("@vehicleGuard.canAccess(#vehicleId, 'WRITE')")
    ResponseEntity<MaintenanceService.ComponentInspectionResponse> recordComponentInspection(
        @PathVariable UUID vehicleId,
        @PathVariable UUID componentId,
        @Valid @RequestBody CreateInspectionRequest request
    ) {
        MaintenanceService.ComponentInspectionResponse created = maintenanceService.recordComponentInspection(
            SecurityUtils.requireCurrentUserId(),
            vehicleId,
            componentId,
            new MaintenanceService.ComponentInspectionCommand(
                request.inspectedDate(),
                request.odometerAtInspection(),
                request.conditionStatus(),
                request.notes(),
                request.inspectionCost()
            )
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    private static MaintenanceService.MaintenanceCommand toCommand(UpsertMaintenanceRequest request) {
        return new MaintenanceService.MaintenanceCommand(
            request.category(),
            request.title(),
            request.description(),
            request.serviceDate(),
            request.odometerAtService(),
            request.providerName(),
            request.providerLocation(),
            request.totalCost(),
            request.invoiceDocId(),
            request.nextDueDate(),
            request.nextDueOdometer()
        );
    }

    private static MaintenanceService.ComponentHealthCommand toCommand(UpsertComponentHealthRequest request) {
        return new MaintenanceService.ComponentHealthCommand(
            request.componentType(),
            request.brandModel(),
            request.installedDate(),
            request.installedOdometer(),
            request.conditionStatus(),
            request.warrantyExpiryDate(),
            request.notes(),
            request.expectedIntervalKm(),
            request.expectedIntervalMonths(),
            request.replacementCost(),
            request.lastInspectedDate()
        );
    }

    record UpsertMaintenanceRequest(
        @NotNull MaintenanceCategory category,
        @NotBlank @Size(max = 150) String title,
        @Size(max = 3000) String description,
        @NotNull LocalDate serviceDate,
        @Min(0) Long odometerAtService,
        @Size(max = 150) String providerName,
        @Size(max = 255) String providerLocation,
        @DecimalMin("0.00") BigDecimal totalCost,
        UUID invoiceDocId,
        LocalDate nextDueDate,
        @Min(0) Long nextDueOdometer
    ) {
    }

    record UpsertComponentHealthRequest(
        @NotNull ComponentType componentType,
        @Size(max = 150) String brandModel,
        LocalDate installedDate,
        @Min(0) Long installedOdometer,
        ComponentConditionStatus conditionStatus,
        LocalDate warrantyExpiryDate,
        @Size(max = 2000) String notes,
        @Min(1) Long expectedIntervalKm,
        @Min(1) Integer expectedIntervalMonths,
        @DecimalMin("0.00") BigDecimal replacementCost,
        LocalDate lastInspectedDate
    ) {
    }

    record CreateInspectionRequest(
        LocalDate inspectedDate,
        @Min(0) Long odometerAtInspection,
        @NotNull ComponentConditionStatus conditionStatus,
        @Size(max = 2000) String notes,
        @DecimalMin("0.00") BigDecimal inspectionCost
    ) {
    }
}
