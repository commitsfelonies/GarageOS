package com.garageos.expenses.internal;

import com.garageos.expenses.ExpenseSubtype;
import com.garageos.maintenance.MaintenanceCategory;
import com.garageos.maintenance.MaintenanceRecordChangedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
class MaintenanceExpenseSyncListener {

    private static final String SOURCE_MAINTENANCE = "MAINTENANCE_RECORD";

    private final ExpenseEntryRepository expenseEntryRepository;

    MaintenanceExpenseSyncListener(ExpenseEntryRepository expenseEntryRepository) {
        this.expenseEntryRepository = expenseEntryRepository;
    }

    @EventListener
    void onMaintenanceRecordChanged(MaintenanceRecordChangedEvent event) {
        if (event.action() == MaintenanceRecordChangedEvent.ChangeAction.DELETED) {
            expenseEntryRepository.deleteBySourceTypeAndSourceRefId(SOURCE_MAINTENANCE, event.recordId());
            return;
        }

        String expenseCategory = event.category() == MaintenanceCategory.REPAIR ? "REPAIR" : "MAINTENANCE";
        ExpenseSubtype subtype = mapSubtype(event.category());
        String title = event.title().length() > 150 ? event.title().substring(0, 150) : event.title();

        ExpenseEntryEntity entry = expenseEntryRepository
            .findBySourceTypeAndSourceRefId(SOURCE_MAINTENANCE, event.recordId())
            .map(existing -> {
                existing.updateFromSource(
                    expenseCategory,
                    subtype.name(),
                    event.totalCost(),
                    event.serviceDate(),
                    title,
                    event.invoiceDocId()
                );
                return existing;
            })
            .orElseGet(() -> new ExpenseEntryEntity(
                event.accountId(),
                event.vehicleId(),
                expenseCategory,
                subtype.name(),
                null,
                null,
                SOURCE_MAINTENANCE,
                event.recordId(),
                event.totalCost(),
                event.serviceDate(),
                title,
                null,
                event.invoiceDocId(),
                event.actorUserId()
            ));

        expenseEntryRepository.save(entry);
    }

    private static ExpenseSubtype mapSubtype(MaintenanceCategory category) {
        return switch (category) {
            case OIL_CHANGE -> ExpenseSubtype.OIL_LUBRICANTS;
            case TYRES -> ExpenseSubtype.TYRES_PUNCTURE;
            case BATTERY -> ExpenseSubtype.BATTERY_REPLACEMENT;
            case REPAIR -> ExpenseSubtype.LOCAL_MECHANIC_REPAIR;
            case GENERAL_SERVICE, BRAKES, INSPECTION, OTHER -> ExpenseSubtype.GENERAL_MAINTENANCE;
        };
    }
}
