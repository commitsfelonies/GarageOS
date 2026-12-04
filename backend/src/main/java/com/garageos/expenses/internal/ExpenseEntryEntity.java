package com.garageos.expenses.internal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "expense_entries")
class ExpenseEntryEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "account_id", nullable = false)
    private UUID accountId;

    @Column(name = "vehicle_id", nullable = false)
    private UUID vehicleId;

    @Column(nullable = false, length = 40)
    private String category;

    @Column(name = "expense_subtype", length = 60)
    private String expenseSubtype;

    @Column(name = "payment_method", length = 30)
    private String paymentMethod;

    @Column(name = "metadata_json", columnDefinition = "TEXT")
    private String metadataJson;

    @Column(name = "source_type", nullable = false, length = 30)
    private String sourceType;

    @Column(name = "source_ref_id")
    private UUID sourceRefId;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    @Column(name = "incurred_date", nullable = false)
    private LocalDate incurredDate;

    @Column(nullable = false, length = 150)
    private String title;

    @Column(columnDefinition = "TEXT")
    private String notes;

    @Column(name = "receipt_doc_id")
    private UUID receiptDocId;

    @Column(name = "external_txn_id", length = 120)
    private String externalTxnId;

    @Column(nullable = false, length = 30)
    private String provenance = "USER_ENTERED";

    @Column(name = "created_by_user_id")
    private UUID createdByUserId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    protected ExpenseEntryEntity() {
    }

    ExpenseEntryEntity(
        UUID accountId,
        UUID vehicleId,
        String category,
        String expenseSubtype,
        String paymentMethod,
        String metadataJson,
        String sourceType,
        UUID sourceRefId,
        BigDecimal amount,
        LocalDate incurredDate,
        String title,
        String notes,
        UUID receiptDocId,
        UUID createdByUserId
    ) {
        this.accountId = accountId;
        this.vehicleId = vehicleId;
        this.category = category;
        this.expenseSubtype = expenseSubtype;
        this.paymentMethod = paymentMethod;
        this.metadataJson = metadataJson;
        this.sourceType = sourceType;
        this.sourceRefId = sourceRefId;
        this.amount = amount;
        this.incurredDate = incurredDate;
        this.title = title;
        this.notes = notes;
        this.receiptDocId = receiptDocId;
        this.createdByUserId = createdByUserId;
    }

    void updateFromSource(
        String category,
        String expenseSubtype,
        BigDecimal amount,
        LocalDate incurredDate,
        String title,
        UUID receiptDocId
    ) {
        this.category = category;
        this.expenseSubtype = expenseSubtype;
        this.amount = amount;
        this.incurredDate = incurredDate;
        this.title = title;
        this.receiptDocId = receiptDocId;
    }

    void updateManual(
        String category,
        String expenseSubtype,
        String paymentMethod,
        String metadataJson,
        BigDecimal amount,
        LocalDate incurredDate,
        String title,
        String notes,
        UUID receiptDocId
    ) {
        this.category = category;
        this.expenseSubtype = expenseSubtype;
        this.paymentMethod = paymentMethod;
        this.metadataJson = metadataJson;
        this.amount = amount;
        this.incurredDate = incurredDate;
        this.title = title.trim();
        this.notes = notes != null && !notes.isBlank() ? notes.trim() : null;
        this.receiptDocId = receiptDocId;
    }

    static ExpenseEntryEntity createFastagImported(
        UUID accountId,
        UUID vehicleId,
        String metadataJson,
        BigDecimal amount,
        LocalDate incurredDate,
        String title,
        String notes,
        String externalTxnId,
        UUID createdByUserId
    ) {
        ExpenseEntryEntity entity = new ExpenseEntryEntity(
            accountId,
            vehicleId,
            "TOLL",
            "FASTAG_TOLL",
            "FASTAG",
            metadataJson,
            "FASTAG_IMPORT",
            null,
            amount,
            incurredDate,
            title,
            notes,
            null,
            createdByUserId
        );
        entity.externalTxnId = externalTxnId;
        entity.provenance = "IMPORTED";
        return entity;
    }

    UUID getId() {
        return id;
    }

    UUID getAccountId() {
        return accountId;
    }

    UUID getVehicleId() {
        return vehicleId;
    }

    String getCategory() {
        return category;
    }

    String getExpenseSubtype() {
        return expenseSubtype;
    }

    String getPaymentMethod() {
        return paymentMethod;
    }

    String getMetadataJson() {
        return metadataJson;
    }

    String getSourceType() {
        return sourceType;
    }

    UUID getSourceRefId() {
        return sourceRefId;
    }

    BigDecimal getAmount() {
        return amount;
    }

    LocalDate getIncurredDate() {
        return incurredDate;
    }

    String getTitle() {
        return title;
    }

    String getNotes() {
        return notes;
    }

    UUID getReceiptDocId() {
        return receiptDocId;
    }

    String getExternalTxnId() {
        return externalTxnId;
    }

    String getProvenance() {
        return provenance;
    }

    Instant getCreatedAt() {
        return createdAt;
    }
}
