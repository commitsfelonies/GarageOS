package com.garageos.obd.internal;

import java.util.Locale;
import java.util.Map;

final class DtcCatalog {

    private static final Map<String, DecodedDtc> KNOWN_CODES = Map.ofEntries(
        Map.entry("P0101", new DecodedDtc("P0101", "Powertrain / Air-Fuel", "MODERATE",
            "Mass Air Flow (MAF) sensor circuit range/performance issue",
            "Inspect air filter cleanliness, intake hose clamps, and MAF sensor wiring.")),
        Map.entry("P0115", new DecodedDtc("P0115", "Cooling System", "MODERATE",
            "Engine Coolant Temperature (ECT) sensor circuit malfunction",
            "Check coolant sensor connector and verify cold/hot temperature plausibility.")),
        Map.entry("P0128", new DecodedDtc("P0128", "Cooling System", "LOW",
            "Coolant thermostat temperature below regulating threshold",
            "Thermostat may be stuck open; inspect warm-up behaviour and thermostat operation.")),
        Map.entry("P0171", new DecodedDtc("P0171", "Fuel Trim / Intake", "MODERATE",
            "System too lean (Bank 1)",
            "Check for vacuum leaks, dirty injectors, low fuel pressure, or intake leaks.")),
        Map.entry("P0172", new DecodedDtc("P0172", "Fuel Trim / Intake", "MODERATE",
            "System too rich (Bank 1)",
            "Inspect clogged air filter, leaking fuel injector, or faulty oxygen sensor.")),
        Map.entry("P0300", new DecodedDtc("P0300", "Ignition / Combustion", "URGENT",
            "Random or multiple-cylinder misfire detected",
            "Avoid sustained high load; inspect spark plugs, ignition coils, fuel quality, and compression.")),
        Map.entry("P0301", new DecodedDtc("P0301", "Ignition / Combustion", "URGENT",
            "Cylinder 1 misfire detected",
            "Inspect Cylinder 1 spark plug, ignition coil pack, and injector connector.")),
        Map.entry("P0302", new DecodedDtc("P0302", "Ignition / Combustion", "URGENT",
            "Cylinder 2 misfire detected",
            "Inspect Cylinder 2 spark plug, ignition coil pack, and injector connector.")),
        Map.entry("P0303", new DecodedDtc("P0303", "Ignition / Combustion", "URGENT",
            "Cylinder 3 misfire detected",
            "Inspect Cylinder 3 spark plug, ignition coil pack, and injector connector.")),
        Map.entry("P0304", new DecodedDtc("P0304", "Ignition / Combustion", "URGENT",
            "Cylinder 4 misfire detected",
            "Inspect Cylinder 4 spark plug, ignition coil pack, and injector connector.")),
        Map.entry("P0420", new DecodedDtc("P0420", "Emissions / Exhaust", "MODERATE",
            "Catalyst system efficiency below threshold (Bank 1)",
            "Verify downstream O2 sensor readings, exhaust leaks, and catalytic converter health.")),
        Map.entry("P0562", new DecodedDtc("P0562", "Electrical / Battery", "MODERATE",
            "System voltage low",
            "Test 12V battery state of health, alternator charging voltage, and battery terminals.")),
        Map.entry("U0100", new DecodedDtc("U0100", "CAN Network", "URGENT",
            "Lost communication with ECM/PCM",
            "Check ECU power fuses, grounds, and CAN-bus wiring harness.")),
        Map.entry("C0035", new DecodedDtc("C0035", "ABS / Wheel Speed", "URGENT",
            "Left front wheel speed sensor circuit fault",
            "Inspect wheel speed sensor wiring and tone ring; ABS/ESC intervention may be reduced."))
    );

    private DtcCatalog() {
    }

    static DecodedDtc decode(String rawCode) {
        if (rawCode == null || rawCode.isBlank()) {
            return new DecodedDtc("", "Unknown", "LOW", "Empty diagnostic code", "Enter a valid OBD-II code such as P0300.");
        }
        String code = rawCode.trim().toUpperCase(Locale.ROOT);
        DecodedDtc known = KNOWN_CODES.get(code);
        if (known != null) {
            return known;
        }
        String system = switch (code.charAt(0)) {
            case 'P' -> "Powertrain (Engine / Transmission)";
            case 'C' -> "Chassis (ABS / Steering / Suspension)";
            case 'B' -> "Body (Airbag / HVAC / Lighting)";
            case 'U' -> "Network / Vehicle Communication Bus";
            default -> "Vehicle Subsystem";
        };
        return new DecodedDtc(
            code,
            system,
            code.startsWith("P03") || code.startsWith("U0") ? "URGENT" : "MODERATE",
            "Standard OBD-II trouble code " + code + " (" + system + ")",
            "Cross-check freeze-frame PIDs with a workshop scan tool; codes indicate fault circuits rather than confirmed part failures."
        );
    }

    record DecodedDtc(
        String code,
        String subsystem,
        String severity,
        String description,
        String guidance
    ) {
    }
}
