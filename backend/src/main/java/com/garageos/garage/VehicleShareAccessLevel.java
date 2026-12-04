package com.garageos.garage;

import com.garageos.identity.AccessLevel;

public enum VehicleShareAccessLevel {
    NONE,
    READ,
    WRITE,
    ADMIN;

    public boolean satisfies(AccessLevel level) {
        return switch (this) {
            case NONE -> false;
            case READ -> level == AccessLevel.READ;
            case WRITE -> level == AccessLevel.READ || level == AccessLevel.WRITE;
            case ADMIN -> true;
        };
    }
}
