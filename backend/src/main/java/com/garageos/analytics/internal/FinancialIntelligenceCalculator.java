package com.garageos.analytics.internal;

import com.garageos.expenses.ExpenseReadApi;
import com.garageos.garage.VehicleAccessApi;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

final class FinancialIntelligenceCalculator {

    private static final String FORECAST_DISCLAIMER =
        "Estimated projection based on your trailing ownership expenses and annualized renewals — not a guaranteed future cost.";

    private FinancialIntelligenceCalculator() {
    }

    static List<PeriodCostPerKmPoint> computePeriodCostPerKm(
        List<ExpenseReadApi.ExpenseRecord> expenses,
        List<VehicleAccessApi.OdometerPoint> timeline
    ) {
        if (expenses == null || expenses.isEmpty()) {
            return List.of();
        }

        Map<String, BigDecimal> monthlySpend = new TreeMap<>();
        for (ExpenseReadApi.ExpenseRecord e : expenses) {
            String key = String.format("%04d-%02d", e.incurredDate().getYear(), e.incurredDate().getMonthValue());
            monthlySpend.merge(key, e.amount(), BigDecimal::add);
        }

        Map<String, List<VehicleAccessApi.OdometerPoint>> odoByMonth = new TreeMap<>();
        if (timeline != null) {
            for (VehicleAccessApi.OdometerPoint pt : timeline) {
                ZonedDateTime zdt = pt.recordedAt().atZone(ZoneOffset.UTC);
                String key = String.format("%04d-%02d", zdt.getYear(), zdt.getMonthValue());
                odoByMonth.computeIfAbsent(key, ignored -> new ArrayList<>()).add(pt);
            }
        }

        // Sort timeline points chronologically to anchor each month's distance accurately
        List<VehicleAccessApi.OdometerPoint> sortedTimeline = timeline == null
            ? List.of()
            : timeline.stream().sorted(Comparator.comparing(VehicleAccessApi.OdometerPoint::recordedAt)).toList();

        List<PeriodCostPerKmPoint> result = new ArrayList<>();
        for (Map.Entry<String, BigDecimal> entry : monthlySpend.entrySet()) {
            String month = entry.getKey();
            BigDecimal spend = entry.getValue().setScale(2, RoundingMode.HALF_UP);
            long distanceKm = estimateMonthDistance(month, odoByMonth.get(month), sortedTimeline);
            BigDecimal costPerKm = distanceKm > 0
                ? spend.divide(BigDecimal.valueOf(distanceKm), 2, RoundingMode.HALF_UP)
                : null;
            result.add(new PeriodCostPerKmPoint(month, spend, distanceKm, costPerKm));
        }
        return result;
    }

    private static long estimateMonthDistance(
        String month,
        List<VehicleAccessApi.OdometerPoint> monthPoints,
        List<VehicleAccessApi.OdometerPoint> allSortedPoints
    ) {
        if (monthPoints == null || monthPoints.isEmpty()) {
            return 0L;
        }
        long maxInMonth = monthPoints.stream().mapToLong(VehicleAccessApi.OdometerPoint::readingValue).max().orElse(0L);
        long minInMonth = monthPoints.stream().mapToLong(VehicleAccessApi.OdometerPoint::readingValue).min().orElse(0L);

        // If a prior reading before this month exists, anchor from the last reading prior to month start
        VehicleAccessApi.OdometerPoint firstInMonth = monthPoints.stream()
            .min(Comparator.comparing(VehicleAccessApi.OdometerPoint::recordedAt))
            .orElse(null);

        long baseline = minInMonth;
        if (firstInMonth != null && !allSortedPoints.isEmpty()) {
            for (VehicleAccessApi.OdometerPoint pt : allSortedPoints) {
                if (!pt.recordedAt().isBefore(firstInMonth.recordedAt())) {
                    break;
                }
                baseline = pt.readingValue();
            }
        }
        return Math.max(0L, maxInMonth - baseline);
    }

    static ExpenseForecastResponse computeExpenseForecast(List<ExpenseReadApi.ExpenseRecord> expenses) {
        if (expenses == null || expenses.isEmpty()) {
            return new ExpenseForecastResponse(
                BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP),
                BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP),
                BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP),
                0,
                true,
                FORECAST_DISCLAIMER
            );
        }

        // Separate periodic annual compliance (INSURANCE, PUC, TAX) from regular monthly running costs
        BigDecimal complianceAnnualTotal = BigDecimal.ZERO;
        Map<String, BigDecimal> runningMonthlyBuckets = new TreeMap<>();

        for (ExpenseReadApi.ExpenseRecord e : expenses) {
            if ("INSURANCE".equals(e.category()) || "PUC".equals(e.category()) || "TAX".equals(e.category())) {
                complianceAnnualTotal = complianceAnnualTotal.add(e.amount());
            } else {
                String key = String.format("%04d-%02d", e.incurredDate().getYear(), e.incurredDate().getMonthValue());
                runningMonthlyBuckets.merge(key, e.amount(), BigDecimal::add);
            }
        }

        List<String> sortedMonths = new ArrayList<>(runningMonthlyBuckets.keySet());
        int window = Math.min(6, sortedMonths.size());
        BigDecimal trailingRunningTotal = BigDecimal.ZERO;
        for (int i = sortedMonths.size() - window; i < sortedMonths.size(); i++) {
            trailingRunningTotal = trailingRunningTotal.add(runningMonthlyBuckets.get(sortedMonths.get(i)));
        }

        BigDecimal monthlyRunningAvg = window > 0
            ? trailingRunningTotal.divide(BigDecimal.valueOf(window), 2, RoundingMode.HALF_UP)
            : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

        // Amortize compliance over 12 months per year of spend observed
        BigDecimal distinctComplianceYears = BigDecimal.valueOf(
            Math.max(1L, expenses.stream()
                .filter(e -> "INSURANCE".equals(e.category()) || "PUC".equals(e.category()) || "TAX".equals(e.category()))
                .map(e -> e.incurredDate().getYear())
                .collect(Collectors.toSet())
                .size())
        );
        BigDecimal annualizedCompliancePerYear = complianceAnnualTotal.divide(distinctComplianceYears, 2, RoundingMode.HALF_UP);
        BigDecimal monthlyComplianceAllowance = annualizedCompliancePerYear.divide(BigDecimal.valueOf(12), 2, RoundingMode.HALF_UP);

        BigDecimal nextMonth = monthlyRunningAvg.add(monthlyComplianceAllowance).setScale(2, RoundingMode.HALF_UP);
        BigDecimal nextQuarter = nextMonth.multiply(BigDecimal.valueOf(3)).setScale(2, RoundingMode.HALF_UP);
        BigDecimal nextYear = nextMonth.multiply(BigDecimal.valueOf(12)).setScale(2, RoundingMode.HALF_UP);

        int distinctMonthsCount = (int) expenses.stream()
            .map(e -> String.format("%04d-%02d", e.incurredDate().getYear(), e.incurredDate().getMonthValue()))
            .distinct()
            .count();

        return new ExpenseForecastResponse(
            nextMonth,
            nextQuarter,
            nextYear,
            distinctMonthsCount,
            true,
            FORECAST_DISCLAIMER
        );
    }

    record PeriodCostPerKmPoint(
        String period,
        BigDecimal spend,
        long distanceKm,
        BigDecimal costPerKm
    ) {
    }

    record ExpenseForecastResponse(
        BigDecimal estimatedNextMonth,
        BigDecimal estimatedNextQuarter,
        BigDecimal estimatedNextYear,
        int basedOnMonthsCount,
        boolean isEstimate,
        String disclaimer
    ) {
    }
}
