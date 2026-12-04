package com.garageos.garage.internal;

import com.garageos.garage.VehicleAccessApi;
import com.garageos.identity.AccessLevel;
import com.garageos.shared.security.SecurityUtils;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component("vehicleGuard")
public class VehicleGuard {

    private final VehicleAccessApi vehicleAccessApi;

    public VehicleGuard(VehicleAccessApi vehicleAccessApi) {
        this.vehicleAccessApi = vehicleAccessApi;
    }

    public boolean canAccess(UUID vehicleId, String requiredLevel) {
        UUID userId = SecurityUtils.currentPrincipal()
            .map(p -> p.userId())
            .orElse(null);
        if (userId == null || vehicleId == null) {
            return false;
        }
        AccessLevel level = AccessLevel.valueOf(requiredLevel.toUpperCase());
        return vehicleAccessApi.hasVehicleAccess(userId, vehicleId, level);
    }
}
