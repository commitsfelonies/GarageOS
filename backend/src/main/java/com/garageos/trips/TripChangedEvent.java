package com.garageos.trips;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record TripChangedEvent(
    ChangeAction action,
    UUID tripId,
    UUID accountId,
    UUID vehicleId,
    String title,
    BigDecimal otherTripExpense,
    LocalDate tripDate,
    boolean syncOtherExpenseToLedger,
    UUID actorUserId
) {
    public enum ChangeAction {
        CREATED,
        DELETED
    }
}
