package com.garageos.fuel.internal;

import com.garageos.fuel.FuelLogChangedEvent;
import com.garageos.fuel.FuelLogChangedEvent.ChangeAction;
import com.garageos.fuel.FuelReadApi;
import com.garageos.garage.VehicleAccessApi;
import com.garageos.shared.audit.AuditService;
import com.garageos.shared.web.DomainException;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
class FuelService implements FuelReadApi {

    private final FuelLogRepository fuelLogRepository;
    private final VehicleAccessApi vehicleAccessApi;
    private final ApplicationEventPublisher eventPublisher;
    private final AuditService auditService;

    FuelService(
        FuelLogRepository fuelLogRepository,
        VehicleAccessApi vehicleAccessApi,
        ApplicationEventPublisher eventPublisher,
        AuditService auditService
    ) {
        this.fuelLogRepository = fuelLogRepository;
        this.vehicleAccessApi = vehicleAccessApi;
        this.eventPublisher = eventPublisher;
        this.auditService = auditService;
    }

    @Override
    public BigDecimal getAverageEfficiencyForVehicle(UUID vehicleId) {
        return getFuelTrends(vehicleId).averageEfficiency();
    }

    @Override
    public FuelIntelligenceSummary getFuelIntelligenceSummary(UUID vehicleId) {
        FuelTrendsResponse trends = getFuelTrends(vehicleId);
        return new FuelIntelligenceSummary(
            trends.averageEfficiency(),
            trends.latestEfficiency(),
            trends.anomalies().size(),
            trends.anomalies().isEmpty() ? null : trends.anomalies().getLast().message()
        );
    }

    @Override
    public List<FuelLogExportRecord> listFuelLogsForExport(UUID vehicleId) {
        return fuelLogRepository.findAllByVehicleIdOrderByFueledAtDescOdometerReadingDescCreatedAtDesc(vehicleId)
            .stream()
            .map(e -> new FuelLogExportRecord(
                e.getId(),
                e.getVehicleId(),
                e.getOdometerReading(),
                e.getQuantity(),
                e.getUnitPrice(),
                e.getTotalAmount(),
                e.isFullTank(),
                e.getFuelGrade(),
                e.getStationName(),
                e.getCalculatedEfficiency(),
                e.getFueledAt(),
                e.getNotes()
            ))
            .toList();
    }

    List<FuelLogResponse> listFuelLogs(UUID vehicleId) {
        return fuelLogRepository.findAllByVehicleIdOrderByFueledAtDescOdometerReadingDescCreatedAtDesc(vehicleId)
            .stream()
            .map(FuelLogResponse::from)
            .toList();
    }

    @Transactional
    FuelLogResponse createFuelLog(UUID actorUserId, UUID vehicleId, FuelLogCommand cmd) {
        UUID accountId = vehicleAccessApi.findAccountIdForVehicle(vehicleId)
            .orElseThrow(() -> DomainException.notFound("Vehicle not found"));

        ResolvedPricing pricing = resolvePricing(cmd.quantity(), cmd.unitPrice(), cmd.totalAmount());
        Instant fueledAt = cmd.fueledAt() != null ? cmd.fueledAt() : Instant.now();

        FuelLogEntity saved = fuelLogRepository.save(new FuelLogEntity(
            vehicleId,
            cmd.odometerReading(),
            cmd.quantity().setScale(3, RoundingMode.HALF_UP),
            pricing.unitPrice(),
            pricing.totalAmount(),
            cmd.isFullTank(),
            cmd.fuelGrade(),
            cmd.stationName(),
            fueledAt,
            cmd.notes(),
            actorUserId
        ));

        recalculateVehicleEfficiency(vehicleId);

        vehicleAccessApi.syncOdometerFromSource(
            vehicleId,
            saved.getOdometerReading(),
            "FUEL",
            saved.getId(),
            actorUserId,
            saved.getFueledAt()
        );

        eventPublisher.publishEvent(new FuelLogChangedEvent(
            ChangeAction.CREATED,
            saved.getId(),
            accountId,
            vehicleId,
            saved.getTotalAmount(),
            saved.getFueledAt(),
            saved.getStationName(),
            actorUserId
        ));

        if (auditService != null) {
            auditService.record(
                accountId,
                actorUserId,
                "FUEL_LOG",
                saved.getId(),
                "FUEL_LOGGED",
                "{\"reading\":" + saved.getOdometerReading() + ",\"amount\":" + saved.getTotalAmount() + "}"
            );
        }

        return FuelLogResponse.from(
            fuelLogRepository.findById(saved.getId()).orElse(saved)
        );
    }

    @Transactional
    FuelLogResponse updateFuelLog(UUID actorUserId, UUID vehicleId, UUID logId, FuelLogCommand cmd) {
        UUID accountId = vehicleAccessApi.findAccountIdForVehicle(vehicleId)
            .orElseThrow(() -> DomainException.notFound("Vehicle not found"));

        FuelLogEntity existing = fuelLogRepository.findByIdAndVehicleId(logId, vehicleId)
            .orElseThrow(() -> DomainException.notFound("Fuel log not found"));

        ResolvedPricing pricing = resolvePricing(cmd.quantity(), cmd.unitPrice(), cmd.totalAmount());
        Instant fueledAt = cmd.fueledAt() != null ? cmd.fueledAt() : existing.getFueledAt();

        existing.update(
            cmd.odometerReading(),
            cmd.quantity().setScale(3, RoundingMode.HALF_UP),
            pricing.unitPrice(),
            pricing.totalAmount(),
            cmd.isFullTank(),
            cmd.fuelGrade(),
            cmd.stationName(),
            fueledAt,
            cmd.notes()
        );
        fuelLogRepository.saveAndFlush(existing);

        recalculateVehicleEfficiency(vehicleId);

        vehicleAccessApi.syncOdometerFromSource(
            vehicleId,
            existing.getOdometerReading(),
            "FUEL",
            existing.getId(),
            actorUserId,
            existing.getFueledAt()
        );

        eventPublisher.publishEvent(new FuelLogChangedEvent(
            ChangeAction.UPDATED,
            existing.getId(),
            accountId,
            vehicleId,
            existing.getTotalAmount(),
            existing.getFueledAt(),
            existing.getStationName(),
            actorUserId
        ));

        return FuelLogResponse.from(
            fuelLogRepository.findById(existing.getId()).orElse(existing)
        );
    }

    @Transactional
    void deleteFuelLog(UUID actorUserId, UUID vehicleId, UUID logId) {
        UUID accountId = vehicleAccessApi.findAccountIdForVehicle(vehicleId)
            .orElseThrow(() -> DomainException.notFound("Vehicle not found"));

        FuelLogEntity existing = fuelLogRepository.findByIdAndVehicleId(logId, vehicleId)
            .orElseThrow(() -> DomainException.notFound("Fuel log not found"));

        fuelLogRepository.delete(existing);
        fuelLogRepository.flush();

        recalculateVehicleEfficiency(vehicleId);

        eventPublisher.publishEvent(new FuelLogChangedEvent(
            ChangeAction.DELETED,
            logId,
            accountId,
            vehicleId,
            existing.getTotalAmount(),
            existing.getFueledAt(),
            existing.getStationName(),
            actorUserId
        ));
    }

    FuelTrendsResponse getFuelTrends(UUID vehicleId) {
        List<FuelLogEntity> logs = fuelLogRepository
            .findAllByVehicleIdOrderByFueledAtAscOdometerReadingAscCreatedAtAsc(vehicleId);

        BigDecimal totalSpend = BigDecimal.ZERO;
        BigDecimal totalQuantity = BigDecimal.ZERO;
        BigDecimal latestEfficiency = null;
        BigDecimal bestEfficiency = null;

        Long firstFullOdometer = null;
        Long lastFullOdometer = null;
        BigDecimal pendingFuelSinceFull = BigDecimal.ZERO;
        BigDecimal closedIntervalFuel = BigDecimal.ZERO;

        for (FuelLogEntity log : logs) {
            totalSpend = totalSpend.add(log.getTotalAmount());
            totalQuantity = totalQuantity.add(log.getQuantity());

            if (log.getCalculatedEfficiency() != null) {
                latestEfficiency = log.getCalculatedEfficiency();
                if (bestEfficiency == null || log.getCalculatedEfficiency().compareTo(bestEfficiency) > 0) {
                    bestEfficiency = log.getCalculatedEfficiency();
                }
            }

            if (firstFullOdometer == null) {
                if (log.isFullTank()) {
                    firstFullOdometer = log.getOdometerReading();
                    lastFullOdometer = log.getOdometerReading();
                }
            } else {
                pendingFuelSinceFull = pendingFuelSinceFull.add(log.getQuantity());
                if (log.isFullTank()) {
                    lastFullOdometer = log.getOdometerReading();
                    closedIntervalFuel = closedIntervalFuel.add(pendingFuelSinceFull);
                    pendingFuelSinceFull = BigDecimal.ZERO;
                }
            }
        }

        BigDecimal averageEfficiency = null;
        if (firstFullOdometer != null && lastFullOdometer != null
            && lastFullOdometer > firstFullOdometer
            && closedIntervalFuel.compareTo(BigDecimal.ZERO) > 0) {
            averageEfficiency = BigDecimal.valueOf(lastFullOdometer - firstFullOdometer)
                .divide(closedIntervalFuel, 3, RoundingMode.HALF_UP);
        }

        long trackedDistance = 0L;
        BigDecimal fuelCostPerKm = null;
        if (logs.size() >= 2) {
            trackedDistance = logs.getLast().getOdometerReading() - logs.getFirst().getOdometerReading();
            if (trackedDistance > 0) {
                BigDecimal spendAfterBaseline = totalSpend.subtract(logs.getFirst().getTotalAmount());
                fuelCostPerKm = spendAfterBaseline
                    .divide(BigDecimal.valueOf(trackedDistance), 2, RoundingMode.HALF_UP);
            }
        }

        List<FuelTrendPoint> points = logs.stream()
            .map(l -> new FuelTrendPoint(
                l.getId(),
                l.getFueledAt(),
                l.getOdometerReading(),
                l.getQuantity(),
                l.getUnitPrice(),
                l.getTotalAmount(),
                l.isFullTank(),
                l.getCalculatedEfficiency(),
                l.getStationName()
            ))
            .toList();

        List<FuelPeriodStat> monthlyStats = aggregatePeriodStats(logs, false);
        List<FuelPeriodStat> yearlyStats = aggregatePeriodStats(logs, true);
        List<FuelAnomaly> anomalies = detectEfficiencyAnomalies(logs);

        return new FuelTrendsResponse(
            totalSpend.setScale(2, RoundingMode.HALF_UP),
            totalQuantity.setScale(3, RoundingMode.HALF_UP),
            trackedDistance,
            averageEfficiency,
            latestEfficiency,
            bestEfficiency,
            fuelCostPerKm,
            logs.size(),
            points,
            monthlyStats,
            yearlyStats,
            anomalies
        );
    }

    private static List<FuelPeriodStat> aggregatePeriodStats(List<FuelLogEntity> logs, boolean yearly) {
        Map<String, List<FuelLogEntity>> buckets = new TreeMap<>();
        for (FuelLogEntity log : logs) {
            ZonedDateTime dt = log.getFueledAt().atZone(ZoneOffset.UTC);
            String key = yearly
                ? String.valueOf(dt.getYear())
                : String.format("%04d-%02d", dt.getYear(), dt.getMonthValue());
            buckets.computeIfAbsent(key, ignored -> new ArrayList<>()).add(log);
        }

        List<FuelPeriodStat> stats = new ArrayList<>();
        for (Map.Entry<String, List<FuelLogEntity>> entry : buckets.entrySet()) {
            List<FuelLogEntity> list = entry.getValue();
            BigDecimal spend = BigDecimal.ZERO;
            BigDecimal qty = BigDecimal.ZERO;
            BigDecimal effSum = BigDecimal.ZERO;
            int effCount = 0;

            for (FuelLogEntity l : list) {
                spend = spend.add(l.getTotalAmount());
                qty = qty.add(l.getQuantity());
                if (l.getCalculatedEfficiency() != null) {
                    effSum = effSum.add(l.getCalculatedEfficiency());
                    effCount++;
                }
            }
            BigDecimal avgEff = effCount > 0
                ? effSum.divide(BigDecimal.valueOf(effCount), 2, RoundingMode.HALF_UP)
                : null;
            stats.add(new FuelPeriodStat(
                entry.getKey(),
                list.size(),
                qty.setScale(3, RoundingMode.HALF_UP),
                spend.setScale(2, RoundingMode.HALF_UP),
                avgEff
            ));
        }
        return stats;
    }

    private static List<FuelAnomaly> detectEfficiencyAnomalies(List<FuelLogEntity> logs) {
        List<FuelAnomaly> result = new ArrayList<>();
        List<BigDecimal> priorEfficiencies = new ArrayList<>();

        for (FuelLogEntity log : logs) {
            BigDecimal eff = log.getCalculatedEfficiency();
            if (eff == null) {
                continue;
            }
            if (priorEfficiencies.size() >= 2) {
                BigDecimal baseline = priorEfficiencies.stream()
                    .reduce(BigDecimal.ZERO, BigDecimal::add)
                    .divide(BigDecimal.valueOf(priorEfficiencies.size()), 3, RoundingMode.HALF_UP);
                if (baseline.compareTo(BigDecimal.ZERO) > 0) {
                    double pctDiff = ((eff.doubleValue() - baseline.doubleValue()) / baseline.doubleValue()) * 100.0;
                    if (pctDiff <= -25.0) {
                        result.add(new FuelAnomaly(
                            log.getId(),
                            log.getFueledAt(),
                            eff,
                            baseline.setScale(2, RoundingMode.HALF_UP),
                            String.format("%.1f%% drop vs %.1f baseline", pctDiff, baseline.doubleValue())
                        ));
                    } else if (pctDiff >= 35.0) {
                        result.add(new FuelAnomaly(
                            log.getId(),
                            log.getFueledAt(),
                            eff,
                            baseline.setScale(2, RoundingMode.HALF_UP),
                            String.format("+%.1f%% spike vs %.1f baseline", pctDiff, baseline.doubleValue())
                        ));
                    }
                }
            }
            priorEfficiencies.add(eff);
            if (priorEfficiencies.size() > 6) {
                priorEfficiencies.removeFirst();
            }
        }
        return result;
    }

    private void recalculateVehicleEfficiency(UUID vehicleId) {
        List<FuelLogEntity> chronological = fuelLogRepository
            .findAllByVehicleIdOrderByFueledAtAscOdometerReadingAscCreatedAtAsc(vehicleId);
        FuelEfficiencyCalculator.recalculate(chronological);
        fuelLogRepository.saveAll(chronological);
    }

    private static ResolvedPricing resolvePricing(
        BigDecimal quantity,
        BigDecimal unitPrice,
        BigDecimal totalAmount
    ) {
        if (quantity == null || quantity.compareTo(BigDecimal.ZERO) <= 0) {
            throw DomainException.badRequest("Fuel quantity must be greater than zero");
        }
        if (unitPrice == null && totalAmount == null) {
            throw DomainException.badRequest("Provide either unitPrice or totalAmount");
        }

        BigDecimal resolvedTotal = totalAmount != null
            ? totalAmount.setScale(2, RoundingMode.HALF_UP)
            : quantity.multiply(unitPrice).setScale(2, RoundingMode.HALF_UP);

        BigDecimal resolvedUnitPrice = unitPrice != null
            ? unitPrice.setScale(3, RoundingMode.HALF_UP)
            : resolvedTotal.divide(quantity, 3, RoundingMode.HALF_UP);

        return new ResolvedPricing(resolvedUnitPrice, resolvedTotal);
    }

    private record ResolvedPricing(BigDecimal unitPrice, BigDecimal totalAmount) {
    }

    record FuelLogCommand(
        long odometerReading,
        BigDecimal quantity,
        BigDecimal unitPrice,
        BigDecimal totalAmount,
        boolean isFullTank,
        String fuelGrade,
        String stationName,
        Instant fueledAt,
        String notes
    ) {
    }

    record FuelLogResponse(
        UUID id,
        UUID vehicleId,
        long odometerReading,
        BigDecimal quantity,
        BigDecimal unitPrice,
        BigDecimal totalAmount,
        boolean isFullTank,
        String fuelGrade,
        String stationName,
        BigDecimal calculatedEfficiency,
        Instant fueledAt,
        String notes,
        Instant createdAt
    ) {
        static FuelLogResponse from(FuelLogEntity entity) {
            return new FuelLogResponse(
                entity.getId(),
                entity.getVehicleId(),
                entity.getOdometerReading(),
                entity.getQuantity(),
                entity.getUnitPrice(),
                entity.getTotalAmount(),
                entity.isFullTank(),
                entity.getFuelGrade(),
                entity.getStationName(),
                entity.getCalculatedEfficiency(),
                entity.getFueledAt(),
                entity.getNotes(),
                entity.getCreatedAt()
            );
        }
    }

    record FuelTrendPoint(
        UUID fuelLogId,
        Instant fueledAt,
        long odometerReading,
        BigDecimal quantity,
        BigDecimal unitPrice,
        BigDecimal totalAmount,
        boolean isFullTank,
        BigDecimal calculatedEfficiency,
        String stationName
    ) {
    }

    record FuelPeriodStat(
        String period,
        int refuelCount,
        BigDecimal totalQuantity,
        BigDecimal totalSpend,
        BigDecimal averageEfficiency
    ) {
    }

    record FuelAnomaly(
        UUID fuelLogId,
        Instant fueledAt,
        BigDecimal efficiency,
        BigDecimal baselineEfficiency,
        String message
    ) {
    }

    record FuelTrendsResponse(
        BigDecimal totalFuelSpend,
        BigDecimal totalQuantity,
        long trackedDistance,
        BigDecimal averageEfficiency,
        BigDecimal latestEfficiency,
        BigDecimal bestEfficiency,
        BigDecimal fuelCostPerKm,
        int logCount,
        List<FuelTrendPoint> points,
        List<FuelPeriodStat> monthlyStats,
        List<FuelPeriodStat> yearlyStats,
        List<FuelAnomaly> anomalies
    ) {
    }
}
