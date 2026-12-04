package com.garageos.fuel.internal;

import com.garageos.shared.web.DomainException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class FuelEfficiencyCalculatorTest {

    @Test
    void calculatesEfficiencyAcrossFullAndPartialTankIntervals() {
        UUID vehicleId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();

        FuelLogEntity firstFull = new FuelLogEntity(
            vehicleId, 10_000L, new BigDecimal("35.000"), new BigDecimal("100.000"),
            new BigDecimal("3500.00"), true, "PETROL", "Shell", Instant.parse("2026-11-01T10:00:00Z"), null, userId
        );
        FuelLogEntity partial = new FuelLogEntity(
            vehicleId, 10_250L, new BigDecimal("12.000"), new BigDecimal("100.000"),
            new BigDecimal("1200.00"), false, "PETROL", "BPCL", Instant.parse("2026-11-05T10:00:00Z"), null, userId
        );
        FuelLogEntity secondFull = new FuelLogEntity(
            vehicleId, 10_600L, new BigDecimal("28.000"), new BigDecimal("100.000"),
            new BigDecimal("2800.00"), true, "PETROL", "IndianOil", Instant.parse("2026-11-10T10:00:00Z"), null, userId
        );

        FuelEfficiencyCalculator.recalculate(List.of(firstFull, partial, secondFull));

        assertThat(firstFull.getCalculatedEfficiency()).isNull();
        assertThat(partial.getCalculatedEfficiency()).isNull();
        // Distance = 10,600 - 10,000 = 600 km; Fuel = 12 + 28 = 40 L => 15.000 km/L
        assertThat(secondFull.getCalculatedEfficiency()).isEqualByComparingTo("15.000");
    }

    @Test
    void rejectsChronologicallyDecreasingOdometer() {
        UUID vehicleId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();

        FuelLogEntity log1 = new FuelLogEntity(
            vehicleId, 12_000L, new BigDecimal("20.000"), new BigDecimal("100.000"),
            new BigDecimal("2000.00"), true, null, null, Instant.parse("2026-11-01T10:00:00Z"), null, userId
        );
        FuelLogEntity log2 = new FuelLogEntity(
            vehicleId, 11_900L, new BigDecimal("20.000"), new BigDecimal("100.000"),
            new BigDecimal("2000.00"), true, null, null, Instant.parse("2026-11-02T10:00:00Z"), null, userId
        );

        assertThatThrownBy(() -> FuelEfficiencyCalculator.recalculate(List.of(log1, log2)))
            .isInstanceOf(DomainException.class)
            .hasMessageContaining("cannot be lower");
    }
}
