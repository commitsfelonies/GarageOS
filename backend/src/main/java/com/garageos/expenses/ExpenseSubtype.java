package com.garageos.expenses;

public enum ExpenseSubtype {
    FASTAG_TOLL(ExpenseCategory.TOLL, "FASTag / Toll Charges"),
    PUC_CERTIFICATE(ExpenseCategory.PUC, "PUC Certificate"),
    TOWING(ExpenseCategory.TOWING, "Towing Charges"),
    LOCAL_MECHANIC_REPAIR(ExpenseCategory.REPAIR, "Local Mechanic / Repair"),
    FUEL(ExpenseCategory.FUEL, "Fuel"),
    INSURANCE_PREMIUM(ExpenseCategory.INSURANCE, "Insurance Premium"),
    PARKING(ExpenseCategory.PARKING, "Parking Charges"),
    WASHING_DETAILING(ExpenseCategory.WASHING, "Vehicle Washing / Detailing"),
    TYRES_PUNCTURE(ExpenseCategory.MAINTENANCE, "Tyres / Puncture Repair"),
    BATTERY_REPLACEMENT(ExpenseCategory.MAINTENANCE, "Battery Replacement"),
    SPARE_PARTS(ExpenseCategory.PARTS, "Spare Parts"),
    ACCESSORIES(ExpenseCategory.ACCESSORY, "Accessories"),
    OIL_LUBRICANTS(ExpenseCategory.MAINTENANCE, "Oil and Lubricants"),
    GENERAL_MAINTENANCE(ExpenseCategory.MAINTENANCE, "General Maintenance"),
    ROADSIDE_ASSISTANCE(ExpenseCategory.ROADSIDE_ASSISTANCE, "Roadside Assistance"),
    ROAD_TAX_REGISTRATION(ExpenseCategory.TAX, "Road Tax / Registration"),
    TRAFFIC_FINES(ExpenseCategory.FINES, "Traffic Fines / Penalties"),
    CUSTOM(ExpenseCategory.OTHER, "Other / Custom Expense");

    private final ExpenseCategory defaultCategory;
    private final String label;

    ExpenseSubtype(ExpenseCategory defaultCategory, String label) {
        this.defaultCategory = defaultCategory;
        this.label = label;
    }

    public ExpenseCategory defaultCategory() {
        return defaultCategory;
    }

    public String label() {
        return label;
    }

    public static ExpenseSubtype defaultForCategory(ExpenseCategory category) {
        if (category == null) {
            return CUSTOM;
        }
        return switch (category) {
            case FUEL -> FUEL;
            case MAINTENANCE -> GENERAL_MAINTENANCE;
            case REPAIR -> LOCAL_MECHANIC_REPAIR;
            case INSURANCE -> INSURANCE_PREMIUM;
            case PUC -> PUC_CERTIFICATE;
            case TAX -> ROAD_TAX_REGISTRATION;
            case TOLL -> FASTAG_TOLL;
            case PARKING -> PARKING;
            case ACCESSORY -> ACCESSORIES;
            case TOWING -> TOWING;
            case WASHING -> WASHING_DETAILING;
            case PARTS -> SPARE_PARTS;
            case ROADSIDE_ASSISTANCE -> ROADSIDE_ASSISTANCE;
            case FINES -> TRAFFIC_FINES;
            case OTHER -> CUSTOM;
        };
    }
}
