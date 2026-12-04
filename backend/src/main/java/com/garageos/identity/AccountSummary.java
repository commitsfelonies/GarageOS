package com.garageos.identity;

import java.util.UUID;

public record AccountSummary(
    UUID id,
    String name,
    AccountType accountType,
    String currencyCode,
    String distanceUnit,
    String volumeUnit,
    AccountRole role
) {
}
