package com.garageos.reminders.internal;

import com.garageos.reminders.ReminderType;
import com.garageos.reminders.TriggerMode;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class ReminderServiceTest {

    @Test
    void complianceExpiriesBecomeDueWithinFifteenDaysWhileMaintenanceWaitsForDueDate() {
        LocalDate today = LocalDate.of(2026, 12, 3);

        assertThat(ReminderService.isReminderDue(
            ReminderType.INSURANCE_EXPIRY,
            TriggerMode.DATE,
            null,
            today.plusDays(10),
            10_000L,
            today
        )).isTrue();

        assertThat(ReminderService.isReminderDue(
            ReminderType.PUC_EXPIRY,
            TriggerMode.DATE,
            null,
            today.plusDays(30),
            10_000L,
            today
        )).isFalse();

        assertThat(ReminderService.isReminderDue(
            ReminderType.MAINTENANCE,
            TriggerMode.BOTH,
            15_000L,
            today.plusDays(5),
            15_200L,
            today
        )).isTrue();
    }
}
