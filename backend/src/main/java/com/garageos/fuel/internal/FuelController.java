package com.garageos.fuel.internal;

import com.garageos.shared.security.SecurityUtils;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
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
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/vehicles/{vehicleId}/fuel-logs")
class FuelController {

    private final FuelService fuelService;

    FuelController(FuelService fuelService) {
        this.fuelService = fuelService;
    }

    @GetMapping
    @PreAuthorize("@vehicleGuard.canAccess(#vehicleId, 'READ')")
    List<FuelService.FuelLogResponse> listFuelLogs(@PathVariable UUID vehicleId) {
        return fuelService.listFuelLogs(vehicleId);
    }

    @GetMapping("/trends")
    @PreAuthorize("@vehicleGuard.canAccess(#vehicleId, 'READ')")
    FuelService.FuelTrendsResponse getFuelTrends(@PathVariable UUID vehicleId) {
        return fuelService.getFuelTrends(vehicleId);
    }

    @PostMapping
    @PreAuthorize("@vehicleGuard.canAccess(#vehicleId, 'WRITE')")
    ResponseEntity<FuelService.FuelLogResponse> createFuelLog(
        @PathVariable UUID vehicleId,
        @Valid @RequestBody UpsertFuelLogRequest request
    ) {
        FuelService.FuelLogResponse created = fuelService.createFuelLog(
            SecurityUtils.requireCurrentUserId(),
            vehicleId,
            toCommand(request)
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PatchMapping("/{logId}")
    @PreAuthorize("@vehicleGuard.canAccess(#vehicleId, 'WRITE')")
    FuelService.FuelLogResponse updateFuelLog(
        @PathVariable UUID vehicleId,
        @PathVariable UUID logId,
        @Valid @RequestBody UpsertFuelLogRequest request
    ) {
        return fuelService.updateFuelLog(
            SecurityUtils.requireCurrentUserId(),
            vehicleId,
            logId,
            toCommand(request)
        );
    }

    @DeleteMapping("/{logId}")
    @PreAuthorize("@vehicleGuard.canAccess(#vehicleId, 'WRITE')")
    ResponseEntity<Void> deleteFuelLog(
        @PathVariable UUID vehicleId,
        @PathVariable UUID logId
    ) {
        fuelService.deleteFuelLog(SecurityUtils.requireCurrentUserId(), vehicleId, logId);
        return ResponseEntity.noContent().build();
    }

    private static FuelService.FuelLogCommand toCommand(UpsertFuelLogRequest request) {
        return new FuelService.FuelLogCommand(
            request.odometerReading(),
            request.quantity(),
            request.unitPrice(),
            request.totalAmount(),
            request.isFullTank() == null || request.isFullTank(),
            request.fuelGrade(),
            request.stationName(),
            request.fueledAt(),
            request.notes()
        );
    }

    record UpsertFuelLogRequest(
        @Min(0) long odometerReading,
        @NotNull @DecimalMin("0.001") BigDecimal quantity,
        @DecimalMin("0.000") BigDecimal unitPrice,
        @DecimalMin("0.00") BigDecimal totalAmount,
        Boolean isFullTank,
        @Size(max = 40) String fuelGrade,
        @Size(max = 150) String stationName,
        Instant fueledAt,
        @Size(max = 2000) String notes
    ) {
    }
}
