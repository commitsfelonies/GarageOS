package com.garageos.reminders.internal;

import com.garageos.compliance.ComplianceRecordChangedEvent;
import com.garageos.garage.VehicleOdometerUpdatedEvent;
import com.garageos.reminders.ReminderType;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
class ReminderEventSyncListener {

    private final ReminderService reminderService;

    ReminderEventSyncListener(ReminderService reminderService) {
        this.reminderService = reminderService;
    }

    @EventListener
    void onOdometerUpdated(VehicleOdometerUpdatedEvent event) {
        reminderService.evaluateForVehicleOdometer(event.vehicleId(), event.currentOdometer());
    }

    @EventListener
    void onComplianceRecordChanged(ComplianceRecordChangedEvent event) {
        if (event.action() == ComplianceRecordChangedEvent.ChangeAction.DELETED) {
            return;
        }
        ReminderType reminderType = event.kind() == ComplianceRecordChangedEvent.ComplianceKind.INSURANCE
            ? ReminderType.INSURANCE_EXPIRY
            : ReminderType.PUC_EXPIRY;
        String reminderTitle = event.kind() == ComplianceRecordChangedEvent.ComplianceKind.INSURANCE
            ? "Renew " + event.title()
            : "Renew " + event.title();

        if (reminderTitle.length() > 150) {
            reminderTitle = reminderTitle.substring(0, 150);
        }

        reminderService.syncComplianceExpiryReminder(
            event.vehicleId(),
            reminderType,
            reminderTitle,
            event.expiryDate()
        );
    }
}
