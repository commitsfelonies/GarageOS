package com.garageos.expenses.internal;

import com.garageos.compliance.ComplianceRecordChangedEvent;
import com.garageos.expenses.ExpenseSubtype;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
class ComplianceExpenseSyncListener {

    private final ExpenseEntryRepository expenseEntryRepository;

    ComplianceExpenseSyncListener(ExpenseEntryRepository expenseEntryRepository) {
        this.expenseEntryRepository = expenseEntryRepository;
    }

    @EventListener
    void onComplianceRecordChanged(ComplianceRecordChangedEvent event) {
        boolean isInsurance = event.kind() == ComplianceRecordChangedEvent.ComplianceKind.INSURANCE;
        String sourceType = isInsurance ? "INSURANCE_POLICY" : "PUC_CERTIFICATE";
        String category = isInsurance ? "INSURANCE" : "PUC";
        ExpenseSubtype subtype = isInsurance ? ExpenseSubtype.INSURANCE_PREMIUM : ExpenseSubtype.PUC_CERTIFICATE;

        if (event.action() == ComplianceRecordChangedEvent.ChangeAction.DELETED) {
            expenseEntryRepository.deleteBySourceTypeAndSourceRefId(sourceType, event.recordId());
            return;
        }

        String title = event.title().length() > 150 ? event.title().substring(0, 150) : event.title();
        ExpenseEntryEntity entry = expenseEntryRepository
            .findBySourceTypeAndSourceRefId(sourceType, event.recordId())
            .map(existing -> {
                existing.updateFromSource(
                    category,
                    subtype.name(),
                    event.costAmount(),
                    event.effectiveDate(),
                    title,
                    event.documentId()
                );
                return existing;
            })
            .orElseGet(() -> new ExpenseEntryEntity(
                event.accountId(),
                event.vehicleId(),
                category,
                subtype.name(),
                null,
                null,
                sourceType,
                event.recordId(),
                event.costAmount(),
                event.effectiveDate(),
                title,
                null,
                event.documentId(),
                event.actorUserId()
            ));

        expenseEntryRepository.save(entry);
    }
}
