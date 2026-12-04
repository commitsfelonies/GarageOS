package com.garageos.maintenance;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record MaintenanceRecordChangedEvent(
    ChangeAction action,
    UUID recordId,
    UUID accountId,
    UUID vehicleId,
    MaintenanceCategory category,
    String title,
    BigDecimal totalCost,
    LocalDate serviceDate,
    UUID invoiceDocId,
    UUID actorUserId
) {
    public enum ChangeAction {
        CREATED,
        UPDATED,
        DELETED
    }
}
