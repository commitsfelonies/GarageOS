package com.garageos.reminders;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface ReminderReadApi {

    ReminderCounts countOpenRemindersForAccount(UUID accountId);

    VehicleReminderSummary summarizeVehicleReminders(UUID vehicleId);

    List<ReminderExportRecord> listRemindersForExport(UUID vehicleId);

    record ReminderCounts(
        int upcomingCount,
        int dueCount,
        int expiringComplianceCount
    ) {
    }

    record VehicleReminderSummary(
        int activeCount,
        int dueCount,
        int dueMaintenanceCount
    ) {
    }

    record ReminderExportRecord(
        UUID id,
        UUID vehicleId,
        String title,
        ReminderType reminderType,
        TriggerMode triggerMode,
        Long dueOdometer,
        LocalDate dueDate,
        ReminderStatus status
    ) {
    }
}
