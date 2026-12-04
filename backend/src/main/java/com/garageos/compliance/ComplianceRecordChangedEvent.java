package com.garageos.compliance;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record ComplianceRecordChangedEvent(
    ChangeAction action,
    ComplianceKind kind,
    UUID recordId,
    UUID accountId,
    UUID vehicleId,
    String title,
    BigDecimal costAmount,
    LocalDate effectiveDate,
    LocalDate expiryDate,
    UUID documentId,
    UUID actorUserId
) {
    public enum ChangeAction {
        CREATED,
        UPDATED,
        DELETED
    }

    public enum ComplianceKind {
        INSURANCE,
        PUC
    }
}
