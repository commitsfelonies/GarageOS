package com.garageos.analytics.internal;

import com.garageos.compliance.ComplianceReadApi;
import com.garageos.compliance.EmissionResult;
import com.garageos.compliance.VerificationStatus;
import com.garageos.fuel.FuelReadApi;
import com.garageos.maintenance.ComponentConditionStatus;
import com.garageos.maintenance.MaintenanceReadApi;
import com.garageos.reminders.ReminderReadApi;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

final class VehicleHealthScoreCalculator {

    private static final String DISCLAIMER =
        "Informational index only based on owner-logged maintenance, component health, and compliance data. "
            + "It does not represent or replace a certified mechanical or roadworthiness safety inspection.";

    private VehicleHealthScoreCalculator() {
    }

    static VehicleHealthScoreResponse compute(
        UUID vehicleId,
        String displayName,
        String registrationNumber,
        ComplianceReadApi.VehicleComplianceSummary compliance,
        MaintenanceReadApi.VehicleMaintenanceSnapshot maintenance,
        ReminderReadApi.VehicleReminderSummary reminders,
        FuelReadApi.FuelIntelligenceSummary fuel,
        int odometerLogCount
    ) {
        LocalDate today = LocalDate.now();
        List<HealthFactor> factors = new ArrayList<>();
        List<String> missingSignals = new ArrayList<>();
        List<String> recommendations = new ArrayList<>();

        // 1. Administrative Compliance Score (0..100)
        int insuranceScore = scoreInsurance(compliance, today, factors, missingSignals, recommendations);
        int pucScore = scorePuc(compliance, today, factors, missingSignals, recommendations);
        int complianceScore = Math.max(0, Math.min(100, insuranceScore + pucScore));

        // 2. Mechanical Condition Score (0..100)
        int mechanicalScore = scoreMechanical(
            maintenance, reminders, fuel, odometerLogCount, factors, missingSignals, recommendations
        );

        int overallScore = (int) Math.round(complianceScore * 0.40 + mechanicalScore * 0.60);

        int signalCategoriesPresent = 0;
        if (compliance != null && compliance.insuranceExpiryDate() != null) signalCategoriesPresent++;
        if (compliance != null && compliance.pucExpiryDate() != null) signalCategoriesPresent++;
        if (maintenance != null && (maintenance.recordCount() > 0 || !maintenance.components().isEmpty())) {
            signalCategoriesPresent++;
        }
        if (fuel != null && (fuel.averageEfficiency() != null || fuel.latestEfficiency() != null)) {
            signalCategoriesPresent++;
        }

        String confidenceLevel = signalCategoriesPresent >= 4
            ? "HIGH"
            : (signalCategoriesPresent >= 2 ? "MODERATE" : "LOW");

        String summaryBand = overallScore >= 80
            ? "HEALTHY"
            : (overallScore >= 55 ? "ATTENTION_NEEDED" : "AT_RISK");

        return new VehicleHealthScoreResponse(
            vehicleId,
            displayName,
            registrationNumber,
            overallScore,
            complianceScore,
            mechanicalScore,
            summaryBand,
            confidenceLevel,
            factors,
            missingSignals,
            recommendations,
            DISCLAIMER
        );
    }

    private static int scoreInsurance(
        ComplianceReadApi.VehicleComplianceSummary compliance,
        LocalDate today,
        List<HealthFactor> factors,
        List<String> missingSignals,
        List<String> recommendations
    ) {
        if (compliance == null || compliance.insuranceExpiryDate() == null) {
            missingSignals.add("No insurance policy recorded");
            recommendations.add("Add your active motor insurance policy in Insurance & PUC Compliance.");
            factors.add(new HealthFactor(
                "COMPLIANCE", "Insurance Policy", 0, "MISSING",
                "No insurance record found for this vehicle."
            ));
            return 0;
        }
        long daysLeft = ChronoUnit.DAYS.between(today, compliance.insuranceExpiryDate());
        boolean official = compliance.insuranceVerificationStatus() == VerificationStatus.VERIFIED_OFFICIAL;
        if (daysLeft < 0) {
            recommendations.add("Renew expired insurance policy immediately.");
            factors.add(new HealthFactor(
                "COMPLIANCE", "Insurance Policy", 0, "CRITICAL",
                "Expired " + Math.abs(daysLeft) + " day(s) ago (" + compliance.insuranceExpiryDate() + ")."
            ));
            return 0;
        }
        if (daysLeft <= 15) {
            recommendations.add("Insurance expires within " + daysLeft + " days — schedule renewal.");
            factors.add(new HealthFactor(
                "COMPLIANCE", "Insurance Policy", 25, "WARNING",
                "Valid but expiring in " + daysLeft + " day(s)."
            ));
            return 25;
        }
        int pts = official ? 50 : 42;
        factors.add(new HealthFactor(
            "COMPLIANCE", "Insurance Policy", pts, "POSITIVE",
            "Active until " + compliance.insuranceExpiryDate()
                + (official ? " (VERIFIED_OFFICIAL)." : " (USER_ENTERED — verify or attach copy).")
        ));
        return pts;
    }

    private static int scorePuc(
        ComplianceReadApi.VehicleComplianceSummary compliance,
        LocalDate today,
        List<HealthFactor> factors,
        List<String> missingSignals,
        List<String> recommendations
    ) {
        if (compliance == null || compliance.pucExpiryDate() == null) {
            missingSignals.add("No PUC certificate recorded");
            recommendations.add("Log your Pollution Under Control (PUC) certificate.");
            factors.add(new HealthFactor(
                "COMPLIANCE", "PUC Certificate", 0, "MISSING",
                "No PUC certificate found for this vehicle."
            ));
            return 0;
        }
        if (compliance.pucEmissionResult() == EmissionResult.FAIL) {
            recommendations.add("Latest PUC emission test failed — service vehicle emissions and re-test.");
            factors.add(new HealthFactor(
                "COMPLIANCE", "PUC Certificate", 0, "CRITICAL",
                "Latest PUC certificate status is FAIL."
            ));
            return 0;
        }
        long daysLeft = ChronoUnit.DAYS.between(today, compliance.pucExpiryDate());
        boolean official = compliance.pucVerificationStatus() == VerificationStatus.VERIFIED_OFFICIAL;
        if (daysLeft < 0) {
            recommendations.add("Renew expired PUC certificate.");
            factors.add(new HealthFactor(
                "COMPLIANCE", "PUC Certificate", 0, "CRITICAL",
                "PUC expired " + Math.abs(daysLeft) + " day(s) ago."
            ));
            return 0;
        }
        if (daysLeft <= 15) {
            recommendations.add("PUC expires within " + daysLeft + " days.");
            factors.add(new HealthFactor(
                "COMPLIANCE", "PUC Certificate", 25, "WARNING",
                "PUC expires in " + daysLeft + " day(s)."
            ));
            return 25;
        }
        int pts = official ? 50 : 42;
        factors.add(new HealthFactor(
            "COMPLIANCE", "PUC Certificate", pts, "POSITIVE",
            "Valid PASS until " + compliance.pucExpiryDate()
                + (official ? " (VERIFIED_OFFICIAL)." : " (USER_ENTERED).")
        ));
        return pts;
    }

    private static int scoreMechanical(
        MaintenanceReadApi.VehicleMaintenanceSnapshot maintenance,
        ReminderReadApi.VehicleReminderSummary reminders,
        FuelReadApi.FuelIntelligenceSummary fuel,
        int odometerLogCount,
        List<HealthFactor> factors,
        List<String> missingSignals,
        List<String> recommendations
    ) {
        int score = 100;

        if (maintenance == null || maintenance.recordCount() == 0) {
            score -= 10;
            missingSignals.add("No maintenance or service records logged");
            recommendations.add("Log your last periodic service to establish maintenance baseline.");
            factors.add(new HealthFactor(
                "MECHANICAL", "Service History", -10, "MISSING",
                "No service records logged yet."
            ));
        } else {
            factors.add(new HealthFactor(
                "MECHANICAL", "Service History", 0, "POSITIVE",
                maintenance.recordCount() + " service record(s) tracked; last on " + maintenance.lastServiceDate() + "."
            ));
        }

        if (maintenance == null || maintenance.components().isEmpty()) {
            score -= 10;
            missingSignals.add("No wear components (battery, tyres, brakes, oil) tracked");
            recommendations.add("Track key wear components (tyres, battery, brake pads, engine oil).");
            factors.add(new HealthFactor(
                "MECHANICAL", "Component Condition", -10, "MISSING",
                "No component condition records logged."
            ));
        } else {
            int penalty = 0;
            int criticalCount = 0;
            int replaceSoonCount = 0;
            int monitorCount = 0;
            for (MaintenanceReadApi.ComponentSummary comp : maintenance.components()) {
                if (comp.conditionStatus() == ComponentConditionStatus.CRITICAL) {
                    penalty += 25;
                    criticalCount++;
                } else if (comp.conditionStatus() == ComponentConditionStatus.REPLACE_SOON) {
                    penalty += 15;
                    replaceSoonCount++;
                } else if (comp.conditionStatus() == ComponentConditionStatus.MONITOR) {
                    penalty += 5;
                    monitorCount++;
                }
            }
            penalty = Math.min(60, penalty);
            score -= penalty;
            if (criticalCount > 0 || replaceSoonCount > 0) {
                recommendations.add(
                    "Inspect/replace " + (criticalCount + replaceSoonCount)
                        + " flagged wear component(s) marked CRITICAL or REPLACE_SOON."
                );
                factors.add(new HealthFactor(
                    "MECHANICAL", "Component Condition", -penalty,
                    criticalCount > 0 ? "CRITICAL" : "WARNING",
                    criticalCount + " CRITICAL, " + replaceSoonCount + " REPLACE_SOON, " + monitorCount + " MONITOR."
                ));
            } else {
                factors.add(new HealthFactor(
                    "MECHANICAL", "Component Condition", -penalty,
                    monitorCount > 0 ? "WARNING" : "POSITIVE",
                    maintenance.components().size() + " component(s) tracked"
                        + (monitorCount > 0 ? " (" + monitorCount + " under MONITOR)." : " in GOOD status.")
                ));
            }
        }

        if (reminders != null && reminders.dueMaintenanceCount() > 0) {
            int remPenalty = Math.min(30, reminders.dueMaintenanceCount() * 12);
            score -= remPenalty;
            recommendations.add("Complete or snooze " + reminders.dueMaintenanceCount() + " due maintenance reminder(s).");
            factors.add(new HealthFactor(
                "MECHANICAL", "Upcoming / Due Maintenance", -remPenalty, "WARNING",
                reminders.dueMaintenanceCount() + " maintenance reminder(s) currently DUE."
            ));
        }

        if (fuel != null && fuel.anomalyCount() > 0) {
            score -= 10;
            recommendations.add("Review recent fuel economy anomaly: " + fuel.latestAnomalyMessage());
            factors.add(new HealthFactor(
                "MECHANICAL", "Fuel Efficiency Stability", -10, "WARNING",
                fuel.latestAnomalyMessage() != null ? fuel.latestAnomalyMessage() : "Unusual efficiency shift detected."
            ));
        }

        if (odometerLogCount < 2) {
            missingSignals.add("Insufficient odometer history for usage-rate prediction");
        }

        return Math.max(0, Math.min(100, score));
    }

    record HealthFactor(
        String category,
        String label,
        int impactPoints,
        String status,
        String explanation
    ) {
    }

    record VehicleHealthScoreResponse(
        UUID vehicleId,
        String displayName,
        String registrationNumber,
        int overallScore,
        int complianceScore,
        int mechanicalScore,
        String summaryBand,
        String confidenceLevel,
        List<HealthFactor> factors,
        List<String> missingDataSignals,
        List<String> recommendations,
        String disclaimer
    ) {
    }
}
