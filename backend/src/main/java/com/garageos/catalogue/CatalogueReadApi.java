package com.garageos.catalogue;

import java.util.Optional;
import java.util.UUID;

public interface CatalogueReadApi {

    Optional<CatalogueModelSummary> findModel(UUID catalogueModelId);

    ParsedRtoPrefix parseIndianRegistration(String rawRegistration);

    record CatalogueModelSummary(
        UUID id,
        String manufacturer,
        String model,
        String generation,
        BodyStyle bodyStyle,
        String vehicleType,
        String photoUrl,
        String assetLocation,
        AssetAvailabilityStatus assetAvailabilityStatus
    ) {
    }

    record ParsedRtoPrefix(
        boolean validFormat,
        String normalizedRegistration,
        boolean bhSeries,
        String stateCode,
        String stateName,
        String rtoPrefix,
        String rtoOffice,
        String validationNote
    ) {
    }
}
