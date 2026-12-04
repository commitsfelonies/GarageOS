package com.garageos.expenses.internal;

import com.garageos.expenses.ExpenseSubtype;
import com.garageos.fuel.FuelLogChangedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.ZoneOffset;

@Component
class FuelExpenseSyncListener {

    private static final String SOURCE_FUEL_LOG = "FUEL_LOG";

    private final ExpenseEntryRepository expenseEntryRepository;

    FuelExpenseSyncListener(ExpenseEntryRepository expenseEntryRepository) {
        this.expenseEntryRepository = expenseEntryRepository;
    }

    @EventListener
    void onFuelLogChanged(FuelLogChangedEvent event) {
        if (event.action() == FuelLogChangedEvent.ChangeAction.DELETED) {
            expenseEntryRepository.deleteBySourceTypeAndSourceRefId(SOURCE_FUEL_LOG, event.fuelLogId());
            return;
        }

        LocalDate incurredDate = event.fueledAt().atZone(ZoneOffset.UTC).toLocalDate();
        String title = event.stationName() != null && !event.stationName().isBlank()
            ? "Fuel · " + event.stationName()
            : "Fuel Refill";
        if (title.length() > 150) {
            title = title.substring(0, 150);
        }

        final String finalTitle = title;
        ExpenseEntryEntity entry = expenseEntryRepository
            .findBySourceTypeAndSourceRefId(SOURCE_FUEL_LOG, event.fuelLogId())
            .map(existing -> {
                existing.updateFromSource(
                    "FUEL",
                    ExpenseSubtype.FUEL.name(),
                    event.totalAmount(),
                    incurredDate,
                    finalTitle,
                    null
                );
                return existing;
            })
            .orElseGet(() -> new ExpenseEntryEntity(
                event.accountId(),
                event.vehicleId(),
                "FUEL",
                ExpenseSubtype.FUEL.name(),
                null,
                null,
                SOURCE_FUEL_LOG,
                event.fuelLogId(),
                event.totalAmount(),
                incurredDate,
                finalTitle,
                null,
                null,
                event.actorUserId()
            ));

        expenseEntryRepository.save(entry);
    }
}
