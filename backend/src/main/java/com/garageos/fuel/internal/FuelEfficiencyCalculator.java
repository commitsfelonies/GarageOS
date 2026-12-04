package com.garageos.fuel.internal;

import com.garageos.shared.web.DomainException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/**
 * Computes full-tank-to-full-tank fuel efficiency across chronologically sorted refuel logs.
 * Partial fills accumulate fuel volume until the next full tank closes the interval.
 */
final class FuelEfficiencyCalculator {

    private FuelEfficiencyCalculator() {
    }

    static void recalculate(List<FuelLogEntity> chronologicalLogs) {
        Long previousOdometer = null;
        Long lastFullTankOdometer = null;
        BigDecimal accumulatedFuel = BigDecimal.ZERO;

        for (FuelLogEntity log : chronologicalLogs) {
            if (previousOdometer != null && log.getOdometerReading() < previousOdometer) {
                throw DomainException.conflict(
                    "Odometer reading (" + log.getOdometerReading()
                        + ") cannot be lower than an earlier fuel log (" + previousOdometer + ")"
                );
            }
            previousOdometer = log.getOdometerReading();

            if (lastFullTankOdometer == null) {
                log.setCalculatedEfficiency(null);
                if (log.isFullTank()) {
                    lastFullTankOdometer = log.getOdometerReading();
                    accumulatedFuel = BigDecimal.ZERO;
                }
                continue;
            }

            accumulatedFuel = accumulatedFuel.add(log.getQuantity());
            if (log.isFullTank()) {
                long distance = log.getOdometerReading() - lastFullTankOdometer;
                if (distance > 0 && accumulatedFuel.compareTo(BigDecimal.ZERO) > 0) {
                    BigDecimal efficiency = BigDecimal.valueOf(distance)
                        .divide(accumulatedFuel, 3, RoundingMode.HALF_UP);
                    log.setCalculatedEfficiency(efficiency);
                } else {
                    log.setCalculatedEfficiency(null);
                }
                lastFullTankOdometer = log.getOdometerReading();
                accumulatedFuel = BigDecimal.ZERO;
            } else {
                log.setCalculatedEfficiency(null);
            }
        }
    }
}
