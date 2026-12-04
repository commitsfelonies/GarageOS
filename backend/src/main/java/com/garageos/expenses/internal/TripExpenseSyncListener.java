package com.garageos.expenses.internal;

import com.garageos.expenses.ExpenseSubtype;
import com.garageos.trips.TripChangedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Component
class TripExpenseSyncListener {

    private static final String SOURCE_TRIP_LOG = "TRIP_LOG";

    private final ExpenseEntryRepository expenseEntryRepository;

    TripExpenseSyncListener(ExpenseEntryRepository expenseEntryRepository) {
        this.expenseEntryRepository = expenseEntryRepository;
    }

    @EventListener
    void onTripChanged(TripChangedEvent event) {
        if (event.action() == TripChangedEvent.ChangeAction.DELETED || !event.syncOtherExpenseToLedger()) {
            expenseEntryRepository.deleteBySourceTypeAndSourceRefId(SOURCE_TRIP_LOG, event.tripId());
            return;
        }
        if (event.otherTripExpense() == null || event.otherTripExpense().compareTo(BigDecimal.ZERO) <= 0) {
            return;
        }

        String title = event.title() != null && event.title().length() > 150
            ? event.title().substring(0, 150)
            : event.title();

        ExpenseEntryEntity entry = expenseEntryRepository
            .findBySourceTypeAndSourceRefId(SOURCE_TRIP_LOG, event.tripId())
            .map(existing -> {
                existing.updateFromSource(
                    "OTHER",
                    ExpenseSubtype.CUSTOM.name(),
                    event.otherTripExpense(),
                    event.tripDate(),
                    title,
                    null
                );
                return existing;
            })
            .orElseGet(() -> new ExpenseEntryEntity(
                event.accountId(),
                event.vehicleId(),
                "OTHER",
                ExpenseSubtype.CUSTOM.name(),
                null,
                null,
                SOURCE_TRIP_LOG,
                event.tripId(),
                event.otherTripExpense(),
                event.tripDate(),
                title,
                "Synced from trip log",
                null,
                event.actorUserId()
            ));

        expenseEntryRepository.save(entry);
    }
}
