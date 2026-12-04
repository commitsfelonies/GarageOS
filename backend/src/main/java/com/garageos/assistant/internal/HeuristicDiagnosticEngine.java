package com.garageos.assistant.internal;

import com.garageos.fuel.FuelReadApi;
import com.garageos.garage.VehicleAccessApi;
import com.garageos.maintenance.ComponentConditionStatus;
import com.garageos.maintenance.MaintenanceReadApi;
import com.garageos.obd.ObdReadApi;
import com.garageos.reminders.ReminderReadApi;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

final class HeuristicDiagnosticEngine {

    private HeuristicDiagnosticEngine() {
    }

    static DiagnosticOutcome evaluate(
        String symptomQuery,
        VehicleAccessApi.VehicleSpecs specs,
        MaintenanceReadApi.VehicleMaintenanceSnapshot maintenance,
        FuelReadApi.FuelIntelligenceSummary fuel,
        ReminderReadApi.VehicleReminderSummary reminders,
        ObdReadApi.ObdSnapshotSummary obd
    ) {
        String q = symptomQuery.toLowerCase(Locale.ROOT);
        List<String> possibleCauses = new ArrayList<>();
        List<String> recommendedChecks = new ArrayList<>();
        String urgency = "LOW";

        // 1. Live OBD telemetry & fault codes
        if (obd != null) {
            if (obd.dtcCodes() != null && !obd.dtcCodes().isEmpty()) {
                possibleCauses.add("Active/stored OBD-II trouble codes detected: " + String.join(", ", obd.dtcCodes()));
                recommendedChecks.add("Run freeze-frame inspection on codes " + String.join(", ", obd.dtcCodes()) + " before clearing them.");
                boolean severeDtc = obd.dtcCodes().stream().anyMatch(c -> c.startsWith("P03") || c.startsWith("U0") || c.startsWith("C0"));
                urgency = severeDtc ? "URGENT" : "MODERATE";
            }
            if (obd.batteryVoltage() != null && obd.batteryVoltage().compareTo(new BigDecimal("12.10")) < 0) {
                possibleCauses.add("Low 12V battery resting/key-on voltage recorded (" + obd.batteryVoltage() + "V)");
                recommendedChecks.add("Load-test 12V battery and verify alternator charging voltage (target ~13.8V–14.4V running).");
                urgency = maxUrgency(urgency, "MODERATE");
            }
            if (obd.coolantTempC() != null && obd.coolantTempC() > 105) {
                possibleCauses.add("Elevated engine coolant temperature recorded (" + obd.coolantTempC() + "°C)");
                recommendedChecks.add("Stop driving if overheating; inspect coolant reservoir level, radiator fan operation, and thermostat.");
                urgency = "URGENT";
            }
        }

        // 2. Component health & overdue maintenance
        List<String> criticalComponents = maintenance.components().stream()
            .filter(c -> c.conditionStatus() == ComponentConditionStatus.CRITICAL
                || c.conditionStatus() == ComponentConditionStatus.REPLACE_SOON)
            .map(c -> c.componentType().name() + " (" + c.conditionStatus().name() + ")")
            .toList();
        if (!criticalComponents.isEmpty()) {
            possibleCauses.add("Tracked components flagged for attention: " + String.join(", ", criticalComponents));
            recommendedChecks.add("Prioritize workshop inspection/replacement of flagged components above.");
            boolean hasCritical = maintenance.components().stream()
                .anyMatch(c -> c.conditionStatus() == ComponentConditionStatus.CRITICAL);
            urgency = maxUrgency(urgency, hasCritical ? "URGENT" : "MODERATE");
        }

        if (reminders.dueMaintenanceCount() > 0) {
            possibleCauses.add(reminders.dueMaintenanceCount() + " scheduled maintenance reminder(s) currently overdue");
            recommendedChecks.add("Complete overdue scheduled maintenance items (fluid/filter/wear checks).");
            urgency = maxUrgency(urgency, "MODERATE");
        }

        // 3. Fuel economy drops
        if (fuel.anomalyCount() > 0) {
            possibleCauses.add("Fuel efficiency anomaly detected in recent refuels (" + fuel.latestAnomalyMessage() + ")");
            recommendedChecks.add("Check tyre pressures, air filter cleanliness, spark plugs/injectors, and wheel drag.");
            urgency = maxUrgency(urgency, "MODERATE");
        }

        // 4. Symptom keyword heuristics
        if (containsAny(q, "shake", "vibrat", "misfire", "rough", "jerk")) {
            possibleCauses.add("Possible ignition misfire, worn engine/transmission mount, fouled spark plugs, or wheel imbalance");
            recommendedChecks.add("Note whether vibration occurs at idle (ignition/mounts) or highway speeds (wheel balance/alignment).");
        }
        if (containsAny(q, "brake", "squeal", "grind", "pull", "abs")) {
            possibleCauses.add("Possible brake pad wear reaching indicator tab, glazed rotors, or brake fluid contamination");
            recommendedChecks.add("Visually inspect brake pad thickness through wheel spokes and check brake fluid level/colour.");
            if (containsAny(q, "grind", "soft", "sponge", "no brake")) {
                urgency = "URGENT";
            }
        }
        if (containsAny(q, "start", "crank", "battery", "click", "dead")) {
            possibleCauses.add("Possible weak 12V battery, corroded battery terminals, or starter solenoid draw issue");
            recommendedChecks.add("Inspect terminal tightness/corrosion and measure voltage during cranking.");
        }
        if (containsAny(q, "mileage", "fuel", "average", "economy", "consumption")) {
            possibleCauses.add("Possible under-inflated tyres, clogged air filter, fuel quality variance, or faulty O2 sensor");
            recommendedChecks.add("Verify cold tyre pressures to OEM door-jamb spec and inspect air filter element.");
        }
        if (containsAny(q, "overheat", "coolant", "hot", "steam", "temp")) {
            possibleCauses.add("Possible coolant leak, stuck thermostat, failing radiator fan, or air pocket in cooling circuit");
            recommendedChecks.add("Wait until cold before opening cap; check overflow tank level and fan activation at idle.");
            urgency = "URGENT";
        }

        if (possibleCauses.isEmpty()) {
            possibleCauses.add("No critical telemetry faults logged; symptom may reflect normal wear or early-stage component degradation.");
        }
        if (recommendedChecks.isEmpty()) {
            recommendedChecks.add("Record an OBD-II scan or log current fluid/component condition checks to refine guidance.");
        }

        String summary = String.format(
            "Heuristic assessment for %d %s %s (%s, %d km): identified %d possible factor(s) based on logged symptoms and vehicle records. Urgency: %s.",
            specs.manufacturingYear(),
            specs.manufacturer(),
            specs.model(),
            specs.fuelType(),
            specs.currentOdometer(),
            possibleCauses.size(),
            urgency
        );

        return new DiagnosticOutcome(summary, possibleCauses, recommendedChecks, urgency);
    }

    private static boolean containsAny(String haystack, String... needles) {
        for (String n : needles) {
            if (haystack.contains(n)) {
                return true;
            }
        }
        return false;
    }

    private static String maxUrgency(String a, String b) {
        return urgencyRank(a) >= urgencyRank(b) ? a : b;
    }

    private static int urgencyRank(String u) {
        return switch (u) {
            case "URGENT" -> 3;
            case "MODERATE" -> 2;
            default -> 1;
        };
    }

    record DiagnosticOutcome(
        String summary,
        List<String> possibleCauses,
        List<String> recommendedChecks,
        String urgency
    ) {
    }
}
