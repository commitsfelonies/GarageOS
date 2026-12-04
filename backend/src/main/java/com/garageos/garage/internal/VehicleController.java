package com.garageos.garage.internal;

import com.garageos.garage.FuelType;
import com.garageos.garage.TransmissionType;
import com.garageos.garage.ValuationSource;
import com.garageos.garage.VehicleShareAccessLevel;
import com.garageos.garage.VehicleStatus;
import com.garageos.garage.VehicleType;
import com.garageos.shared.security.SecurityUtils;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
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
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/vehicles")
class VehicleController {

    private final VehicleService vehicleService;

    VehicleController(VehicleService vehicleService) {
        this.vehicleService = vehicleService;
    }

    @GetMapping
    List<VehicleService.VehicleResponse> listVehicles(
        @RequestParam(required = false) UUID accountId,
        @RequestParam(required = false) VehicleStatus status
    ) {
        return vehicleService.listVehicles(SecurityUtils.requireCurrentUserId(), accountId, status);
    }

    @PostMapping
    ResponseEntity<VehicleService.VehicleResponse> createVehicle(
        @Valid @RequestBody CreateVehicleRequest request
    ) {
        VehicleService.VehicleResponse created = vehicleService.createVehicle(
            SecurityUtils.requireCurrentUserId(),
            new VehicleService.CreateVehicleCommand(
                request.accountId(),
                request.vehicleType(),
                request.nickname(),
                request.manufacturer(),
                request.model(),
                request.variant(),
                request.manufacturingYear(),
                request.fuelType(),
                request.transmission(),
                request.registrationNumber(),
                request.vin(),
                request.currentOdometer(),
                request.purchaseDate(),
                request.purchasePrice(),
                request.catalogueModelId(),
                request.generation(),
                request.bodyStyle(),
                request.exteriorColor()
            )
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping("/{vehicleId}")
    @PreAuthorize("@vehicleGuard.canAccess(#vehicleId, 'READ')")
    VehicleService.VehicleResponse getVehicle(@PathVariable UUID vehicleId) {
        return vehicleService.getVehicleForActor(SecurityUtils.requireCurrentUserId(), vehicleId);
    }

    @PatchMapping("/{vehicleId}")
    @PreAuthorize("@vehicleGuard.canAccess(#vehicleId, 'WRITE')")
    VehicleService.VehicleResponse updateVehicle(
        @PathVariable UUID vehicleId,
        @Valid @RequestBody UpdateVehicleRequest request
    ) {
        return vehicleService.updateVehicle(
            vehicleId,
            new VehicleService.UpdateVehicleCommand(
                request.vehicleType(),
                request.nickname(),
                request.manufacturer(),
                request.model(),
                request.variant(),
                request.manufacturingYear(),
                request.fuelType(),
                request.transmission(),
                request.registrationNumber(),
                request.vin(),
                request.purchaseDate(),
                request.purchasePrice(),
                request.status(),
                request.catalogueModelId(),
                request.generation(),
                request.bodyStyle(),
                request.exteriorColor()
            )
        );
    }

    @DeleteMapping("/{vehicleId}")
    @PreAuthorize("@vehicleGuard.canAccess(#vehicleId, 'ADMIN')")
    ResponseEntity<Void> archiveVehicle(@PathVariable UUID vehicleId) {
        vehicleService.archiveVehicle(vehicleId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{vehicleId}/odometer-logs")
    @PreAuthorize("@vehicleGuard.canAccess(#vehicleId, 'READ')")
    List<VehicleService.OdometerLogResponse> listOdometerLogs(@PathVariable UUID vehicleId) {
        return vehicleService.listOdometerLogs(vehicleId);
    }

    @PostMapping("/{vehicleId}/odometer-logs")
    @PreAuthorize("@vehicleGuard.canAccess(#vehicleId, 'WRITE')")
    ResponseEntity<VehicleService.OdometerLogResponse> recordOdometerReading(
        @PathVariable UUID vehicleId,
        @Valid @RequestBody RecordOdometerRequest request
    ) {
        VehicleService.OdometerLogResponse created = vehicleService.recordOdometerReading(
            SecurityUtils.requireCurrentUserId(),
            vehicleId,
            request.readingValue(),
            request.recordedAt()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PostMapping("/{vehicleId}/odometer-corrections")
    @PreAuthorize("@vehicleGuard.canAccess(#vehicleId, 'ADMIN')")
    ResponseEntity<VehicleService.OdometerLogResponse> correctOdometerReading(
        @PathVariable UUID vehicleId,
        @Valid @RequestBody CorrectOdometerRequest request
    ) {
        VehicleService.OdometerLogResponse created = vehicleService.correctOdometerReading(
            SecurityUtils.requireCurrentUserId(),
            vehicleId,
            request.correctedReading(),
            request.reason()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping("/{vehicleId}/emergency-info")
    @PreAuthorize("@vehicleGuard.canAccess(#vehicleId, 'READ')")
    VehicleService.EmergencyInfoResponse getEmergencyInfo(@PathVariable UUID vehicleId) {
        return vehicleService.getEmergencyInfo(vehicleId);
    }

    @PutMapping("/{vehicleId}/emergency-info")
    @PreAuthorize("@vehicleGuard.canAccess(#vehicleId, 'WRITE')")
    VehicleService.EmergencyInfoResponse upsertEmergencyInfo(
        @PathVariable UUID vehicleId,
        @Valid @RequestBody UpsertEmergencyInfoRequest request
    ) {
        return vehicleService.upsertEmergencyInfo(
            SecurityUtils.requireCurrentUserId(),
            vehicleId,
            new VehicleService.EmergencyInfoCommand(
                request.rsaProvider(),
                request.rsaPhone(),
                request.rsaMembershipNumber(),
                request.insuranceHelpline(),
                request.towingContactName(),
                request.towingPhone(),
                request.emergencyContactName(),
                request.emergencyContactPhone(),
                request.medicalNotes()
            )
        );
    }

    @GetMapping("/{vehicleId}/shares")
    @PreAuthorize("@vehicleGuard.canAccess(#vehicleId, 'ADMIN')")
    List<VehicleService.VehicleShareResponse> listVehicleShares(@PathVariable UUID vehicleId) {
        return vehicleService.listVehicleShares(vehicleId);
    }

    @PutMapping("/{vehicleId}/shares")
    @PreAuthorize("@vehicleGuard.canAccess(#vehicleId, 'ADMIN')")
    VehicleService.VehicleShareResponse upsertVehicleShare(
        @PathVariable UUID vehicleId,
        @Valid @RequestBody UpsertVehicleShareRequest request
    ) {
        return vehicleService.upsertVehicleShare(
            SecurityUtils.requireCurrentUserId(),
            vehicleId,
            request.userId(),
            request.accessLevel()
        );
    }

    @DeleteMapping("/{vehicleId}/shares/{targetUserId}")
    @PreAuthorize("@vehicleGuard.canAccess(#vehicleId, 'ADMIN')")
    ResponseEntity<Void> removeVehicleShare(
        @PathVariable UUID vehicleId,
        @PathVariable UUID targetUserId
    ) {
        vehicleService.removeVehicleShare(SecurityUtils.requireCurrentUserId(), vehicleId, targetUserId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{vehicleId}/valuations")
    @PreAuthorize("@vehicleGuard.canAccess(#vehicleId, 'READ')")
    VehicleService.ValuationSummaryResponse getValuationSummary(@PathVariable UUID vehicleId) {
        return vehicleService.getValuationSummary(vehicleId);
    }

    @PostMapping("/{vehicleId}/valuations")
    @PreAuthorize("@vehicleGuard.canAccess(#vehicleId, 'WRITE')")
    ResponseEntity<VehicleService.ValuationResponse> recordValuation(
        @PathVariable UUID vehicleId,
        @Valid @RequestBody RecordValuationRequest request
    ) {
        VehicleService.ValuationResponse created = vehicleService.recordValuation(
            SecurityUtils.requireCurrentUserId(),
            vehicleId,
            new VehicleService.RecordValuationCommand(
                request.estimatedValue(),
                request.valuationDate(),
                request.valuationSource(),
                request.providerName(),
                request.notes()
            )
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping("/{vehicleId}/assignments")
    @PreAuthorize("@vehicleGuard.canAccess(#vehicleId, 'READ')")
    List<VehicleService.VehicleAssignmentResponse> listAssignments(@PathVariable UUID vehicleId) {
        return vehicleService.listAssignments(vehicleId);
    }

    @PutMapping("/{vehicleId}/assignments")
    @PreAuthorize("@vehicleGuard.canAccess(#vehicleId, 'ADMIN')")
    VehicleService.VehicleAssignmentResponse assignVehicle(
        @PathVariable UUID vehicleId,
        @Valid @RequestBody AssignVehicleRequest request
    ) {
        return vehicleService.assignVehicle(
            SecurityUtils.requireCurrentUserId(),
            vehicleId,
            request.assignedUserId(),
            request.assignedFrom(),
            request.notes()
        );
    }

    @DeleteMapping("/{vehicleId}/assignments")
    @PreAuthorize("@vehicleGuard.canAccess(#vehicleId, 'ADMIN')")
    ResponseEntity<Void> unassignVehicle(@PathVariable UUID vehicleId) {
        vehicleService.unassignVehicle(SecurityUtils.requireCurrentUserId(), vehicleId);
        return ResponseEntity.noContent().build();
    }

    record AssignVehicleRequest(
        @NotNull UUID assignedUserId,
        LocalDate assignedFrom,
        @Size(max = 1000) String notes
    ) {
    }

    record CreateVehicleRequest(
        @NotNull UUID accountId,
        @NotNull VehicleType vehicleType,
        @Size(max = 100) String nickname,
        @NotBlank @Size(max = 100) String manufacturer,
        @NotBlank @Size(max = 100) String model,
        @Size(max = 100) String variant,
        @Min(1900) @Max(2100) int manufacturingYear,
        @NotNull FuelType fuelType,
        @NotNull TransmissionType transmission,
        @NotBlank @Size(max = 40) String registrationNumber,
        @Size(max = 50) String vin,
        @Min(0) long currentOdometer,
        LocalDate purchaseDate,
        @DecimalMin("0.00") BigDecimal purchasePrice,
        UUID catalogueModelId,
        @Size(max = 100) String generation,
        @Size(max = 30) String bodyStyle,
        @Size(max = 60) String exteriorColor
    ) {
    }

    record UpdateVehicleRequest(
        @NotNull VehicleType vehicleType,
        @Size(max = 100) String nickname,
        @NotBlank @Size(max = 100) String manufacturer,
        @NotBlank @Size(max = 100) String model,
        @Size(max = 100) String variant,
        @Min(1900) @Max(2100) int manufacturingYear,
        @NotNull FuelType fuelType,
        @NotNull TransmissionType transmission,
        @NotBlank @Size(max = 40) String registrationNumber,
        @Size(max = 50) String vin,
        LocalDate purchaseDate,
        @DecimalMin("0.00") BigDecimal purchasePrice,
        VehicleStatus status,
        UUID catalogueModelId,
        @Size(max = 100) String generation,
        @Size(max = 30) String bodyStyle,
        @Size(max = 60) String exteriorColor
    ) {
    }

    record RecordOdometerRequest(
        @Min(0) long readingValue,
        Instant recordedAt
    ) {
    }

    record CorrectOdometerRequest(
        @Min(0) long correctedReading,
        @NotBlank @Size(max = 500) String reason
    ) {
    }

    record UpsertEmergencyInfoRequest(
        @Size(max = 150) String rsaProvider,
        @Size(max = 40) String rsaPhone,
        @Size(max = 100) String rsaMembershipNumber,
        @Size(max = 40) String insuranceHelpline,
        @Size(max = 150) String towingContactName,
        @Size(max = 40) String towingPhone,
        @Size(max = 150) String emergencyContactName,
        @Size(max = 40) String emergencyContactPhone,
        @Size(max = 2000) String medicalNotes
    ) {
    }

    record UpsertVehicleShareRequest(
        @NotNull UUID userId,
        @NotNull VehicleShareAccessLevel accessLevel
    ) {
    }

    record RecordValuationRequest(
        @NotNull @DecimalMin("0.00") BigDecimal estimatedValue,
        LocalDate valuationDate,
        ValuationSource valuationSource,
        @Size(max = 150) String providerName,
        @Size(max = 500) String notes
    ) {
    }
}
