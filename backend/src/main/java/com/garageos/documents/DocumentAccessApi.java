package com.garageos.documents;

import java.util.UUID;

public interface DocumentAccessApi {

    boolean isActiveDocumentForVehicle(UUID vehicleId, UUID documentId);
}
