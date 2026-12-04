package com.garageos.identity;

public enum AccountRole {
    OWNER,
    CO_OWNER,
    FLEET_ADMIN,
    DRIVER,
    VIEWER;

    public boolean satisfies(AccessLevel requiredLevel) {
        return switch (requiredLevel) {
            case READ -> true;
            case WRITE -> this == OWNER || this == CO_OWNER || this == FLEET_ADMIN || this == DRIVER;
            case ADMIN -> this == OWNER || this == CO_OWNER || this == FLEET_ADMIN;
        };
    }
}
