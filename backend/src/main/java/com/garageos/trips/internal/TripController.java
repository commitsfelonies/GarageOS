package com.garageos.trips.internal;

import com.garageos.shared.security.SecurityUtils;
import com.garageos.trips.TripPurpose;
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
@RequestMapping("/api/v1/vehicles/{vehicleId}/trips")
class TripController {

    private final TripService tripService;

    TripController(TripService tripService) {
        this.tripService = tripService;
    }

    @GetMapping
    @PreAuthorize("@vehicleGuard.canAccess(#vehicleId, 'READ')")
    List<TripService.TripResponse> listTrips(@PathVariable UUID vehicleId) {
        return tripService.listTrips(vehicleId);
    }

    @PostMapping
    @PreAuthorize("@vehicleGuard.canAccess(#vehicleId, 'WRITE')")
    ResponseEntity<TripService.TripResponse> createTrip(
        @PathVariable UUID vehicleId,
        @Valid @RequestBody CreateTripRequest request
    ) {
        TripService.TripResponse created = tripService.createTrip(
            SecurityUtils.requireCurrentUserId(),
            vehicleId,
            new TripService.CreateTripCommand(
                request.purpose(),
                request.origin(),
                request.destination(),
                request.tripDate(),
                request.startOdometer(),
                request.endOdometer(),
                request.distanceKm(),
                request.fuelCost(),
                request.otherTripExpense(),
                request.recordOtherExpenseInLedger(),
                request.notes()
            )
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @DeleteMapping("/{tripId}")
    @PreAuthorize("@vehicleGuard.canAccess(#vehicleId, 'WRITE')")
    ResponseEntity<Void> deleteTrip(
        @PathVariable UUID vehicleId,
        @PathVariable UUID tripId
    ) {
        tripService.deleteTrip(SecurityUtils.requireCurrentUserId(), vehicleId, tripId);
        return ResponseEntity.noContent().build();
    }

    record CreateTripRequest(
        TripPurpose purpose,
        @NotBlank @Size(max = 150) String origin,
        @NotBlank @Size(max = 150) String destination,
        @NotNull LocalDate tripDate,
        @Min(0) long startOdometer,
        @Min(0) Long endOdometer,
        @Min(0) Long distanceKm,
        @DecimalMin("0.00") BigDecimal fuelCost,
        @DecimalMin("0.00") BigDecimal otherTripExpense,
        Boolean recordOtherExpenseInLedger,
        @Size(max = 2000) String notes
    ) {
    }
}
