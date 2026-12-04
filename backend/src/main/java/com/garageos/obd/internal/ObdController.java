package com.garageos.obd.internal;

import com.garageos.obd.ObdAdapterType;
import com.garageos.shared.security.SecurityUtils;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
class ObdController {

    private final ObdService obdService;

    ObdController(ObdService obdService) {
        this.obdService = obdService;
    }

    @GetMapping("/vehicles/{vehicleId}/obd-telemetry")
    @PreAuthorize("@vehicleGuard.canAccess(#vehicleId, 'READ')")
    List<ObdService.ObdSnapshotResponse> listSnapshots(@PathVariable UUID vehicleId) {
        return obdService.listSnapshots(vehicleId);
    }

    @PostMapping("/vehicles/{vehicleId}/obd-telemetry")
    @PreAuthorize("@vehicleGuard.canAccess(#vehicleId, 'WRITE')")
    ResponseEntity<ObdService.ObdSnapshotResponse> recordSnapshot(
        @PathVariable UUID vehicleId,
        @Valid @RequestBody RecordObdRequest request
    ) {
        ObdService.ObdSnapshotResponse created = obdService.recordSnapshot(
            SecurityUtils.requireCurrentUserId(),
            vehicleId,
            new ObdService.RecordObdCommand(
                request.sourceAdapter(),
                request.capturedAt(),
                request.rpm(),
                request.coolantTempC(),
                request.batteryVoltage(),
                request.engineLoadPct(),
                request.speedKmh(),
                request.odometerKm(),
                request.dtcCodes(),
                request.notes()
            )
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @DeleteMapping("/vehicles/{vehicleId}/obd-telemetry/{snapshotId}")
    @PreAuthorize("@vehicleGuard.canAccess(#vehicleId, 'WRITE')")
    ResponseEntity<Void> deleteSnapshot(
        @PathVariable UUID vehicleId,
        @PathVariable UUID snapshotId
    ) {
        obdService.deleteSnapshot(SecurityUtils.requireCurrentUserId(), vehicleId, snapshotId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/obd/dtc-lookup")
    DtcCatalog.DecodedDtc decodeDtc(@RequestParam String code) {
        return DtcCatalog.decode(code);
    }

    record RecordObdRequest(
        ObdAdapterType sourceAdapter,
        Instant capturedAt,
        @Min(0) @Max(20000) Integer rpm,
        @Min(-50) @Max(250) Integer coolantTempC,
        @DecimalMin("0.00") BigDecimal batteryVoltage,
        @Min(0) @Max(100) Integer engineLoadPct,
        @Min(0) @Max(400) Integer speedKmh,
        @Min(0) Long odometerKm,
        List<String> dtcCodes,
        @Size(max = 1000) String notes
    ) {
    }
}
