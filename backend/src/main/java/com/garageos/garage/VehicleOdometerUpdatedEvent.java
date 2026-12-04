package com.garageos.garage;

import java.util.UUID;

public record VehicleOdometerUpdatedEvent(
    UUID vehicleId,
    long currentOdometer
) {
}
