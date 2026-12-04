package com.garageos.fuel;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record FuelLogChangedEvent(
    ChangeAction action,
    UUID fuelLogId,
    UUID accountId,
    UUID vehicleId,
    BigDecimal totalAmount,
    Instant fueledAt,
    String stationName,
    UUID actorUserId
) {
    public enum ChangeAction {
        CREATED,
        UPDATED,
        DELETED
    }
}
