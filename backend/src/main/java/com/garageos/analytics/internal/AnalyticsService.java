package com.garageos.analytics.internal;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.garageos.compliance.ComplianceReadApi;
import com.garageos.compliance.EmissionResult;
import com.garageos.compliance.VerificationStatus;
import com.garageos.expenses.ExpenseReadApi;
import com.garageos.fuel.FuelReadApi;
import com.garageos.garage.VehicleAccessApi;
import com.garageos.identity.AccessLevel;
import com.garageos.identity.AccountAccessApi;
import com.garageos.maintenance.MaintenanceReadApi;
import com.garageos.obd.ObdReadApi;
import com.garageos.reminders.ReminderReadApi;
import com.garageos.shared.audit.AuditService;
import com.garageos.shared.consent.ConsentService;
import com.garageos.shared.web.DomainException;
import com.garageos.trips.TripReadApi;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
class AnalyticsService {

    private final AccountAccessApi accountAccessApi;
    private final VehicleAccessApi vehicleAccessApi;
    private final ExpenseReadApi expenseReadApi;
    private final FuelReadApi fuelReadApi;
    private final ReminderReadApi reminderReadApi;
    private final ComplianceReadApi complianceReadApi;
    private final MaintenanceReadApi maintenanceReadApi;
    private final TripReadApi tripReadApi;
    private final ObdReadApi obdReadApi;
    private final AuditService auditService;
    private final ConsentService consentService;
    private final ObjectMapper objectMapper;

    AnalyticsService(
        AccountAccessApi accountAccessApi,
        VehicleAccessApi vehicleAccessApi,
        ExpenseReadApi expenseReadApi,
        FuelReadApi fuelReadApi,
        ReminderReadApi reminderReadApi,
        ComplianceReadApi complianceReadApi,
        MaintenanceReadApi maintenanceReadApi,
        TripReadApi tripReadApi,
        ObdReadApi obdReadApi,
        AuditService auditService,
        ConsentService consentService,
        ObjectMapper objectMapper
    ) {
        this.accountAccessApi = accountAccessApi;
        this.vehicleAccessApi = vehicleAccessApi;
        this.expenseReadApi = expenseReadApi;
        this.fuelReadApi = fuelReadApi;
        this.reminderReadApi = reminderReadApi;
        this.complianceReadApi = complianceReadApi;
        this.maintenanceReadApi = maintenanceReadApi;
        this.tripReadApi = tripReadApi;
        this.obdReadApi = obdReadApi;
        this.auditService = auditService;
        this.consentService = consentService;
        this.objectMapper = objectMapper;
    }

    DashboardResponse getDashboard(UUID userId, UUID accountId, String period) {
        if (!accountAccessApi.hasAccountAccess(userId, accountId, AccessLevel.READ)) {
            throw DomainException.forbidden("You do not have access to this account");
        }

        boolean annual = "annual".equalsIgnoreCase(period);
        List<VehicleAccessApi.VehicleSummary> vehicles = vehicleAccessApi.findActiveVehiclesByAccount(accountId);
        List<ExpenseReadApi.ExpenseRecord> expenses = expenseReadApi.listAccountExpenses(accountId);
        ReminderReadApi.ReminderCounts reminderCounts = reminderReadApi.countOpenRemindersForAccount(accountId);

        LocalDate today = LocalDate.now();
        BigDecimal totalSpend = BigDecimal.ZERO;
        BigDecimal currentMonthSpend = BigDecimal.ZERO;
        BigDecimal currentYearSpend = BigDecimal.ZERO;
        Map<String, BigDecimal> byCategory = new LinkedHashMap<>();
        Map<String, BigDecimal> seriesMap = new TreeMap<>();

        for (ExpenseReadApi.ExpenseRecord e : expenses) {
            totalSpend = totalSpend.add(e.amount());
            byCategory.merge(e.category(), e.amount(), BigDecimal::add);

            if (e.incurredDate().getYear() == today.getYear()) {
                currentYearSpend = currentYearSpend.add(e.amount());
                if (e.incurredDate().getMonthValue() == today.getMonthValue()) {
                    currentMonthSpend = currentMonthSpend.add(e.amount());
                }
            }

            String bucket = annual
                ? String.valueOf(e.incurredDate().getYear())
                : String.format("%04d-%02d", e.incurredDate().getYear(), e.incurredDate().getMonthValue());
            seriesMap.merge(bucket, e.amount(), BigDecimal::add);
        }

        List<PeriodSpendPoint> timeSeries = seriesMap.entrySet().stream()
            .map(entry -> new PeriodSpendPoint(entry.getKey(), entry.getValue().setScale(2, RoundingMode.HALF_UP)))
            .toList();

        Map<UUID, List<ExpenseReadApi.ExpenseRecord>> expensesByVehicle = expenses.stream()
            .collect(Collectors.groupingBy(ExpenseReadApi.ExpenseRecord::vehicleId));

        List<UUID> vehicleIds = vehicles.stream().map(VehicleAccessApi.VehicleSummary::id).toList();
        Map<UUID, ComplianceReadApi.VehicleComplianceSummary> complianceByVehicle =
            complianceReadApi.findLatestComplianceByVehicleIds(vehicleIds);
        Map<UUID, TripReadApi.VehicleTripStats> tripsByVehicle =
            tripReadApi.summarizeTripsByVehicleIds(vehicleIds);

        List<VehicleComparisonRow> vehicleComparison = new ArrayList<>();
        List<VehicleComplianceOverviewRow> complianceOverview = new ArrayList<>();
        long totalFleetDistance = 0L;
        int totalTripsLogged = 0;
        int fleetAssignedVehiclesCount = 0;

        for (VehicleAccessApi.VehicleSummary v : vehicles) {
            ComplianceReadApi.VehicleComplianceSummary comp = complianceByVehicle.get(v.id());
            TripReadApi.VehicleTripStats tripStats = tripsByVehicle.get(v.id());
            VehicleComparisonRow row = buildComparisonRow(
                v,
                expensesByVehicle.getOrDefault(v.id(), List.of()),
                comp,
                tripStats
            );
            vehicleComparison.add(row);
            totalFleetDistance += row.trackedDistance();
            totalTripsLogged += row.tripsLoggedCount();
            if (v.assignedUserId() != null) {
                fleetAssignedVehiclesCount++;
            }

            complianceOverview.add(new VehicleComplianceOverviewRow(
                v.id(),
                v.displayName(),
                v.registrationNumber(),
                comp != null ? comp.insurerName() : null,
                comp != null ? comp.insuranceExpiryDate() : null,
                comp != null ? comp.insuranceVerificationStatus() : null,
                comp != null ? comp.insuranceVerificationSource() : null,
                comp != null ? comp.insuranceVerifiedAt() : null,
                comp != null ? comp.pucExpiryDate() : null,
                comp != null ? comp.pucEmissionResult() : null,
                comp != null ? comp.pucVerificationStatus() : null,
                comp != null ? comp.pucVerificationSource() : null,
                comp != null ? comp.pucVerifiedAt() : null
            ));
        }

        return new DashboardResponse(
            accountId,
            annual ? "annual" : "monthly",
            vehicles.size(),
            totalSpend.setScale(2, RoundingMode.HALF_UP),
            currentMonthSpend.setScale(2, RoundingMode.HALF_UP),
            currentYearSpend.setScale(2, RoundingMode.HALF_UP),
            reminderCounts.upcomingCount(),
            reminderCounts.dueCount(),
            reminderCounts.expiringComplianceCount(),
            byCategory,
            timeSeries,
            vehicleComparison,
            complianceOverview,
            totalFleetDistance,
            totalTripsLogged,
            fleetAssignedVehiclesCount
        );
    }

    VehicleHealthScoreCalculator.VehicleHealthScoreResponse getVehicleHealthScore(UUID vehicleId) {
        VehicleAccessApi.VehicleSummary vehicle = vehicleAccessApi.findVehicleSummary(vehicleId)
            .orElseThrow(() -> DomainException.notFound("Vehicle not found"));
        return computeHealthScore(vehicle, null);
    }

    private VehicleHealthScoreCalculator.VehicleHealthScoreResponse computeHealthScore(
        VehicleAccessApi.VehicleSummary vehicle,
        ComplianceReadApi.VehicleComplianceSummary prefetchedCompliance
    ) {
        ComplianceReadApi.VehicleComplianceSummary comp = prefetchedCompliance != null
            ? prefetchedCompliance
            : complianceReadApi.findLatestComplianceByVehicleIds(List.of(vehicle.id())).get(vehicle.id());
        MaintenanceReadApi.VehicleMaintenanceSnapshot maint =
            maintenanceReadApi.getVehicleMaintenanceSnapshot(vehicle.id());
        ReminderReadApi.VehicleReminderSummary rem =
            reminderReadApi.summarizeVehicleReminders(vehicle.id());
        FuelReadApi.FuelIntelligenceSummary fuel =
            fuelReadApi.getFuelIntelligenceSummary(vehicle.id());
        int odoCount = vehicleAccessApi.listOdometerTimeline(vehicle.id()).size();

        return VehicleHealthScoreCalculator.compute(
            vehicle.id(),
            vehicle.displayName(),
            vehicle.registrationNumber(),
            comp,
            maint,
            rem,
            fuel,
            odoCount
        );
    }

    VehicleTcoResponse getVehicleTco(UUID vehicleId) {
        VehicleAccessApi.VehicleSummary vehicle = vehicleAccessApi.findVehicleSummary(vehicleId)
            .orElseThrow(() -> DomainException.notFound("Vehicle not found"));

        List<ExpenseReadApi.ExpenseRecord> expenses = expenseReadApi.listVehicleExpenses(vehicleId);
        long trackedDistance = vehicleAccessApi.findTrackedDistance(vehicleId);
        List<VehicleAccessApi.OdometerPoint> timeline = vehicleAccessApi.listOdometerTimeline(vehicleId);
        BigDecimal avgEfficiency = fuelReadApi.getAverageEfficiencyForVehicle(vehicleId);
        Optional<VehicleAccessApi.ValuationSnapshot> latestVal = vehicleAccessApi.findLatestValuation(vehicleId);

        BigDecimal operatingSpend = BigDecimal.ZERO;
        Map<String, BigDecimal> byCategory = new LinkedHashMap<>();
        Map<String, BigDecimal> monthlyMap = new TreeMap<>();

        for (ExpenseReadApi.ExpenseRecord e : expenses) {
            operatingSpend = operatingSpend.add(e.amount());
            byCategory.merge(e.category(), e.amount(), BigDecimal::add);
            String monthKey = String.format("%04d-%02d", e.incurredDate().getYear(), e.incurredDate().getMonthValue());
            monthlyMap.merge(monthKey, e.amount(), BigDecimal::add);
        }

        BigDecimal purchasePrice = vehicle.purchasePrice();
        BigDecimal totalCostOfOwnership = purchasePrice != null
            ? operatingSpend.add(purchasePrice)
            : operatingSpend;

        BigDecimal operatingCostPerKm = trackedDistance > 0
            ? operatingSpend.divide(BigDecimal.valueOf(trackedDistance), 2, RoundingMode.HALF_UP)
            : null;

        BigDecimal tcoPerKm = vehicle.currentOdometer() > 0
            ? totalCostOfOwnership.divide(BigDecimal.valueOf(vehicle.currentOdometer()), 2, RoundingMode.HALF_UP)
            : null;

        List<PeriodSpendPoint> monthlySpend = monthlyMap.entrySet().stream()
            .map(entry -> new PeriodSpendPoint(entry.getKey(), entry.getValue().setScale(2, RoundingMode.HALF_UP)))
            .toList();

        List<FinancialIntelligenceCalculator.PeriodCostPerKmPoint> periodCostPerKm =
            FinancialIntelligenceCalculator.computePeriodCostPerKm(expenses, timeline);
        FinancialIntelligenceCalculator.ExpenseForecastResponse expenseForecast =
            FinancialIntelligenceCalculator.computeExpenseForecast(expenses);

        return new VehicleTcoResponse(
            vehicle.id(),
            vehicle.displayName(),
            vehicle.registrationNumber(),
            vehicle.currentOdometer(),
            trackedDistance,
            vehicle.purchaseDate(),
            purchasePrice,
            operatingSpend.setScale(2, RoundingMode.HALF_UP),
            totalCostOfOwnership.setScale(2, RoundingMode.HALF_UP),
            operatingCostPerKm,
            tcoPerKm,
            avgEfficiency,
            byCategory,
            monthlySpend,
            latestVal.map(VehicleAccessApi.ValuationSnapshot::estimatedValue).orElse(null),
            latestVal.map(v -> v.valuationSource().name()).orElse(null),
            periodCostPerKm,
            expenseForecast
        );
    }

    List<VehicleComparisonRow> compareVehicles(UUID userId, UUID accountId, Set<UUID> vehicleIds) {
        if (!accountAccessApi.hasAccountAccess(userId, accountId, AccessLevel.READ)) {
            throw DomainException.forbidden("You do not have access to this account");
        }

        List<VehicleAccessApi.VehicleSummary> vehicles = vehicleAccessApi.findActiveVehiclesByAccount(accountId);
        List<UUID> ids = vehicles.stream().map(VehicleAccessApi.VehicleSummary::id).toList();
        Map<UUID, List<ExpenseReadApi.ExpenseRecord>> expensesByVehicle = expenseReadApi
            .listAccountExpenses(accountId)
            .stream()
            .collect(Collectors.groupingBy(ExpenseReadApi.ExpenseRecord::vehicleId));
        Map<UUID, ComplianceReadApi.VehicleComplianceSummary> complianceByVehicle =
            complianceReadApi.findLatestComplianceByVehicleIds(ids);
        Map<UUID, TripReadApi.VehicleTripStats> tripsByVehicle =
            tripReadApi.summarizeTripsByVehicleIds(ids);

        return vehicles.stream()
            .filter(v -> vehicleIds == null || vehicleIds.isEmpty() || vehicleIds.contains(v.id()))
            .map(v -> buildComparisonRow(
                v,
                expensesByVehicle.getOrDefault(v.id(), List.of()),
                complianceByVehicle.get(v.id()),
                tripsByVehicle.get(v.id())
            ))
            .toList();
    }

    String exportFleetExpensesCsv(UUID userId, UUID accountId) {
        if (!accountAccessApi.hasAccountAccess(userId, accountId, AccessLevel.READ)) {
            throw DomainException.forbidden("You do not have access to this account");
        }

        Map<UUID, VehicleAccessApi.VehicleSummary> vehiclesById = new LinkedHashMap<>();
        for (VehicleAccessApi.VehicleSummary v : vehicleAccessApi.findActiveVehiclesByAccount(accountId)) {
            vehiclesById.put(v.id(), v);
        }

        List<ExpenseReadApi.ExpenseRecord> expenses = expenseReadApi.listAccountExpenses(accountId);
        StringBuilder csv = new StringBuilder();
        csv.append("Date,Vehicle,Registration,Driver,Category,Source,Title,Amount\n");

        for (ExpenseReadApi.ExpenseRecord e : expenses) {
            VehicleAccessApi.VehicleSummary v = vehiclesById.get(e.vehicleId());
            csv.append(csvCell(e.incurredDate().toString())).append(',')
                .append(csvCell(v != null ? v.displayName() : "")).append(',')
                .append(csvCell(v != null ? v.registrationNumber() : "")).append(',')
                .append(csvCell(v != null && v.assignedUserName() != null ? v.assignedUserName() : "Unassigned")).append(',')
                .append(csvCell(e.category())).append(',')
                .append(csvCell(e.sourceType())).append(',')
                .append(csvCell(e.title())).append(',')
                .append(e.amount().setScale(2, RoundingMode.HALF_UP))
                .append('\n');
        }
        return csv.toString();
    }

    byte[] exportFleetExpensesXlsx(UUID userId, UUID accountId) {
        DashboardResponse dashboard = getDashboard(userId, accountId, "monthly");
        Map<UUID, VehicleAccessApi.VehicleSummary> vehiclesById = new LinkedHashMap<>();
        for (VehicleAccessApi.VehicleSummary v : vehicleAccessApi.findActiveVehiclesByAccount(accountId)) {
            vehiclesById.put(v.id(), v);
        }
        return FleetReportExporter.toExcelWorkbook(dashboard, expenseReadApi.listAccountExpenses(accountId), vehiclesById);
    }

    byte[] exportFleetPdfReport(UUID userId, UUID accountId) {
        DashboardResponse dashboard = getDashboard(userId, accountId, "monthly");
        Map<UUID, VehicleAccessApi.VehicleSummary> vehiclesById = new LinkedHashMap<>();
        for (VehicleAccessApi.VehicleSummary v : vehicleAccessApi.findActiveVehiclesByAccount(accountId)) {
            vehiclesById.put(v.id(), v);
        }
        return FleetReportExporter.toPdfReport(dashboard, expenseReadApi.listAccountExpenses(accountId), vehiclesById);
    }

    @Transactional
    byte[] exportAccountDataZip(UUID userId, UUID accountId) {
        if (!accountAccessApi.hasAccountAccess(userId, accountId, AccessLevel.ADMIN)) {
            throw DomainException.forbidden("Only account owners or administrators can export full account data archives");
        }
        DashboardResponse dashboard = getDashboard(userId, accountId, "monthly");
        String expensesCsv = exportFleetExpensesCsv(userId, accountId);
        List<VehicleAccessApi.VehicleSummary> vehicles = vehicleAccessApi.findActiveVehiclesByAccount(accountId);
        List<ExpenseReadApi.ExpenseRecord> expenses = expenseReadApi.listAccountExpenses(accountId);
        List<FuelReadApi.FuelLogExportRecord> fuelLogs = new ArrayList<>();
        List<MaintenanceReadApi.MaintenanceExportRecord> maintenanceRecords = new ArrayList<>();
        List<TripReadApi.TripExportRecord> trips = new ArrayList<>();
        List<ReminderReadApi.ReminderExportRecord> reminders = new ArrayList<>();
        List<ComplianceReadApi.ComplianceExportBundle> complianceRecords = new ArrayList<>();
        List<ObdReadApi.ObdExportRecord> obdSnapshots = new ArrayList<>();

        for (VehicleAccessApi.VehicleSummary v : vehicles) {
            fuelLogs.addAll(fuelReadApi.listFuelLogsForExport(v.id()));
            maintenanceRecords.addAll(maintenanceReadApi.listMaintenanceForExport(v.id()));
            trips.addAll(tripReadApi.listTripsForExport(v.id()));
            reminders.addAll(reminderReadApi.listRemindersForExport(v.id()));
            complianceRecords.add(complianceReadApi.listComplianceForExport(v.id()));
            obdSnapshots.addAll(obdReadApi.listSnapshotsForExport(v.id()));
        }

        List<ConsentService.ConsentGrantRecord> consents = consentService.listForAccount(accountId, 200);
        List<AuditService.AuditEntry> audits = auditService.listRecentForAccount(accountId, 200);
        auditService.record(accountId, userId, "ACCOUNT", accountId, "ACCOUNT_DATA_EXPORTED", null);
        return FleetReportExporter.toAccountPortabilityZip(
            objectMapper,
            accountId,
            dashboard,
            expensesCsv,
            vehicles,
            expenses,
            fuelLogs,
            maintenanceRecords,
            trips,
            reminders,
            complianceRecords,
            obdSnapshots,
            consents,
            audits
        );
    }

    private static String csvCell(String raw) {
        if (raw == null) {
            return "";
        }
        // Neutralize spreadsheet formula prefixes (=, +, -, @, tab, CR)
        String safe = (!raw.isEmpty() && "=+-@\t\r".indexOf(raw.charAt(0)) >= 0)
            ? "'" + raw
            : raw;
        return "\"" + safe.replace("\"", "\"\"") + "\"";
    }

    private VehicleComparisonRow buildComparisonRow(
        VehicleAccessApi.VehicleSummary vehicle,
        List<ExpenseReadApi.ExpenseRecord> vehicleExpenses,
        ComplianceReadApi.VehicleComplianceSummary compliance,
        TripReadApi.VehicleTripStats tripStats
    ) {
        BigDecimal total = BigDecimal.ZERO;
        BigDecimal fuel = BigDecimal.ZERO;
        BigDecimal maintenance = BigDecimal.ZERO;
        BigDecimal complianceSpend = BigDecimal.ZERO;
        BigDecimal other = BigDecimal.ZERO;

        for (ExpenseReadApi.ExpenseRecord e : vehicleExpenses) {
            total = total.add(e.amount());
            switch (e.category()) {
                case "FUEL" -> fuel = fuel.add(e.amount());
                case "MAINTENANCE", "REPAIR" -> maintenance = maintenance.add(e.amount());
                case "INSURANCE", "PUC" -> complianceSpend = complianceSpend.add(e.amount());
                default -> other = other.add(e.amount());
            }
        }

        long trackedDistance = vehicleAccessApi.findTrackedDistance(vehicle.id());
        BigDecimal costPerKm = trackedDistance > 0
            ? total.divide(BigDecimal.valueOf(trackedDistance), 2, RoundingMode.HALF_UP)
            : null;
        FuelReadApi.FuelIntelligenceSummary fuelInfo = fuelReadApi.getFuelIntelligenceSummary(vehicle.id());
        VehicleHealthScoreCalculator.VehicleHealthScoreResponse health = computeHealthScore(vehicle, compliance);

        return new VehicleComparisonRow(
            vehicle.id(),
            vehicle.displayName(),
            vehicle.registrationNumber(),
            vehicle.assignedUserId(),
            vehicle.assignedUserName(),
            vehicle.currentOdometer(),
            trackedDistance,
            total.setScale(2, RoundingMode.HALF_UP),
            fuel.setScale(2, RoundingMode.HALF_UP),
            maintenance.setScale(2, RoundingMode.HALF_UP),
            complianceSpend.setScale(2, RoundingMode.HALF_UP),
            other.setScale(2, RoundingMode.HALF_UP),
            costPerKm,
            fuelInfo.averageEfficiency(),
            fuelInfo.anomalyCount(),
            tripStats != null ? tripStats.tripCount() : 0,
            tripStats != null ? tripStats.totalTripDistance() : 0L,
            health.overallScore(),
            health.complianceScore(),
            health.mechanicalScore()
        );
    }

    record PeriodSpendPoint(String label, BigDecimal amount) {
    }

    record VehicleComparisonRow(
        UUID vehicleId,
        String displayName,
        String registrationNumber,
        UUID assignedUserId,
        String assignedUserName,
        long currentOdometer,
        long trackedDistance,
        BigDecimal totalSpend,
        BigDecimal fuelSpend,
        BigDecimal maintenanceSpend,
        BigDecimal complianceSpend,
        BigDecimal otherSpend,
        BigDecimal costPerKm,
        BigDecimal averageEfficiency,
        int fuelAnomaliesCount,
        int tripsLoggedCount,
        long tripDistanceKm,
        int healthScore,
        int complianceScore,
        int mechanicalScore
    ) {
    }

    record VehicleComplianceOverviewRow(
        UUID vehicleId,
        String displayName,
        String registrationNumber,
        String insurerName,
        LocalDate insuranceExpiryDate,
        VerificationStatus insuranceVerificationStatus,
        String insuranceVerificationSource,
        Instant insuranceVerifiedAt,
        LocalDate pucExpiryDate,
        EmissionResult pucEmissionResult,
        VerificationStatus pucVerificationStatus,
        String pucVerificationSource,
        Instant pucVerifiedAt
    ) {
    }

    record DashboardResponse(
        UUID accountId,
        String period,
        int activeVehiclesCount,
        BigDecimal totalOwnershipSpend,
        BigDecimal currentMonthSpend,
        BigDecimal currentYearSpend,
        int upcomingRemindersCount,
        int dueRemindersCount,
        int expiringComplianceCount,
        Map<String, BigDecimal> spendByCategory,
        List<PeriodSpendPoint> timeSeries,
        List<VehicleComparisonRow> vehicleComparison,
        List<VehicleComplianceOverviewRow> complianceOverview,
        long totalFleetDistance,
        int totalTripsLogged,
        int fleetAssignedVehiclesCount
    ) {
    }

    record VehicleTcoResponse(
        UUID vehicleId,
        String displayName,
        String registrationNumber,
        long currentOdometer,
        long trackedDistance,
        LocalDate purchaseDate,
        BigDecimal purchasePrice,
        BigDecimal operatingSpend,
        BigDecimal totalCostOfOwnership,
        BigDecimal operatingCostPerKm,
        BigDecimal tcoPerKm,
        BigDecimal averageEfficiency,
        Map<String, BigDecimal> spendByCategory,
        List<PeriodSpendPoint> monthlySpend,
        BigDecimal latestEstimatedValue,
        String latestValuationSource,
        List<FinancialIntelligenceCalculator.PeriodCostPerKmPoint> periodCostPerKm,
        FinancialIntelligenceCalculator.ExpenseForecastResponse expenseForecast
    ) {
    }
}
