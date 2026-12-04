package com.garageos.expenses.internal;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.garageos.documents.DocumentAccessApi;
import com.garageos.expenses.ExpenseCategory;
import com.garageos.expenses.ExpenseReadApi;
import com.garageos.expenses.ExpenseSubtype;
import com.garageos.expenses.PaymentMethod;
import com.garageos.garage.VehicleAccessApi;
import com.garageos.identity.AccessLevel;
import com.garageos.identity.AccountAccessApi;
import com.garageos.shared.audit.AuditService;
import com.garageos.shared.consent.ConsentService;
import com.garageos.shared.web.DomainException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
class ExpenseService implements ExpenseReadApi {

    private static final String SOURCE_MANUAL = "MANUAL";
    private static final String SOURCE_FASTAG_IMPORT = "FASTAG_IMPORT";
    private static final TypeReference<Map<String, String>> METADATA_TYPE = new TypeReference<>() {
    };

    private final ExpenseEntryRepository expenseRepository;
    private final VehicleAccessApi vehicleAccessApi;
    private final DocumentAccessApi documentAccessApi;
    private final AccountAccessApi accountAccessApi;
    private final ObjectMapper objectMapper;
    private final ConsentService consentService;
    private final AuditService auditService;

    ExpenseService(
        ExpenseEntryRepository expenseRepository,
        VehicleAccessApi vehicleAccessApi,
        DocumentAccessApi documentAccessApi,
        AccountAccessApi accountAccessApi,
        ObjectMapper objectMapper,
        ConsentService consentService,
        AuditService auditService
    ) {
        this.expenseRepository = expenseRepository;
        this.vehicleAccessApi = vehicleAccessApi;
        this.documentAccessApi = documentAccessApi;
        this.accountAccessApi = accountAccessApi;
        this.objectMapper = objectMapper;
        this.consentService = consentService;
        this.auditService = auditService;
    }

    @Override
    public List<ExpenseRecord> listAccountExpenses(UUID accountId) {
        return expenseRepository.findAllByAccountIdOrderByIncurredDateDescCreatedAtDesc(accountId)
            .stream()
            .map(ExpenseService::toRecord)
            .toList();
    }

    @Override
    public List<ExpenseRecord> listVehicleExpenses(UUID vehicleId) {
        return expenseRepository.findAllByVehicleIdOrderByIncurredDateDescCreatedAtDesc(vehicleId)
            .stream()
            .map(ExpenseService::toRecord)
            .toList();
    }

    @Override
    public Map<String, BigDecimal> sumByCategory(List<ExpenseRecord> entries) {
        Map<String, BigDecimal> totals = new LinkedHashMap<>();
        for (ExpenseRecord entry : entries) {
            totals.merge(entry.category(), entry.amount(), BigDecimal::add);
        }
        return totals;
    }

    List<ExpenseResponse> getVehicleExpenses(UUID vehicleId, ExpenseCategory category) {
        return expenseRepository.findAllByVehicleIdOrderByIncurredDateDescCreatedAtDesc(vehicleId)
            .stream()
            .filter(e -> category == null || category.name().equals(e.getCategory()))
            .map(this::toResponse)
            .toList();
    }

    @Transactional
    ExpenseResponse createManualExpense(UUID actorUserId, UUID vehicleId, ManualExpenseCommand cmd) {
        UUID accountId = vehicleAccessApi.findAccountIdForVehicle(vehicleId)
            .orElseThrow(() -> DomainException.notFound("Vehicle not found"));

        validateReceipt(vehicleId, cmd.receiptDocId());

        ExpenseSubtype resolvedSubtype = cmd.expenseSubtype() != null
            ? cmd.expenseSubtype()
            : ExpenseSubtype.defaultForCategory(cmd.category());

        ExpenseCategory resolvedCategory = cmd.category() != null
            ? cmd.category()
            : resolvedSubtype.defaultCategory();

        if (resolvedSubtype == ExpenseSubtype.CUSTOM && (cmd.title() == null || cmd.title().isBlank())) {
            throw DomainException.badRequest("Custom expense description is required for Other / Custom Expense");
        }

        String resolvedTitle = buildTitle(resolvedSubtype, cmd.title(), cmd.metadata());
        String metadataJson = serializeMetadata(cmd.metadata());
        String paymentMethod = cmd.paymentMethod() != null ? cmd.paymentMethod().name() : null;

        ExpenseEntryEntity saved = expenseRepository.save(new ExpenseEntryEntity(
            accountId,
            vehicleId,
            resolvedCategory.name(),
            resolvedSubtype.name(),
            paymentMethod,
            metadataJson,
            SOURCE_MANUAL,
            null,
            cmd.amount().setScale(2, RoundingMode.HALF_UP),
            cmd.incurredDate(),
            resolvedTitle,
            cmd.notes() != null && !cmd.notes().isBlank() ? cmd.notes().trim() : null,
            cmd.receiptDocId(),
            actorUserId
        ));
        return toResponse(saved);
    }

    @Transactional
    ExpenseResponse updateManualExpense(UUID vehicleId, UUID expenseId, ManualExpenseCommand cmd) {
        ExpenseEntryEntity existing = expenseRepository.findByIdAndVehicleId(expenseId, vehicleId)
            .orElseThrow(() -> DomainException.notFound("Expense entry not found"));

        if (!SOURCE_MANUAL.equals(existing.getSourceType())) {
            throw DomainException.conflict(
                "Synced " + existing.getSourceType() + " expenses must be edited in their source module"
            );
        }

        validateReceipt(vehicleId, cmd.receiptDocId());

        ExpenseSubtype resolvedSubtype = cmd.expenseSubtype() != null
            ? cmd.expenseSubtype()
            : ExpenseSubtype.defaultForCategory(cmd.category());
        ExpenseCategory resolvedCategory = cmd.category() != null
            ? cmd.category()
            : resolvedSubtype.defaultCategory();

        if (resolvedSubtype == ExpenseSubtype.CUSTOM && (cmd.title() == null || cmd.title().isBlank())) {
            throw DomainException.badRequest("Custom expense description is required for Other / Custom Expense");
        }

        String resolvedTitle = buildTitle(resolvedSubtype, cmd.title(), cmd.metadata());
        String metadataJson = serializeMetadata(cmd.metadata());
        String paymentMethod = cmd.paymentMethod() != null ? cmd.paymentMethod().name() : null;

        existing.updateManual(
            resolvedCategory.name(),
            resolvedSubtype.name(),
            paymentMethod,
            metadataJson,
            cmd.amount().setScale(2, RoundingMode.HALF_UP),
            cmd.incurredDate(),
            resolvedTitle,
            cmd.notes(),
            cmd.receiptDocId()
        );
        return toResponse(expenseRepository.save(existing));
    }

    @Transactional
    void deleteManualExpense(UUID vehicleId, UUID expenseId) {
        ExpenseEntryEntity existing = expenseRepository.findByIdAndVehicleId(expenseId, vehicleId)
            .orElseThrow(() -> DomainException.notFound("Expense entry not found"));

        if (!SOURCE_MANUAL.equals(existing.getSourceType()) && !SOURCE_FASTAG_IMPORT.equals(existing.getSourceType())) {
            throw DomainException.conflict(
                "Synced " + existing.getSourceType() + " expenses must be deleted from their source module"
            );
        }

        expenseRepository.delete(existing);
    }

    @Transactional
    FastagImportResponse importFastagCsv(UUID actorUserId, UUID vehicleId, FastagImportCommand cmd) {
        if (!cmd.consentGranted()) {
            throw DomainException.badRequest(
                "Explicit user consent (DPDP) is required before importing FASTag statement rows."
            );
        }
        UUID accountId = vehicleAccessApi.findAccountIdForVehicle(vehicleId)
            .orElseThrow(() -> DomainException.notFound("Vehicle not found"));

        String sourceName = cmd.sourceName() != null && !cmd.sourceName().isBlank()
            ? cmd.sourceName().trim()
            : "FASTag CSV Statement";

        UUID consentId = consentService.recordConsent(
            accountId,
            actorUserId,
            vehicleId,
            "FASTAG_CSV_IMPORT",
            "Import FASTag toll transactions into GarageOS unified expense ledger",
            sourceName
        );

        FastagCsvParser.ParseResult parsed = FastagCsvParser.parse(cmd.csvContent());
        List<ExpenseResponse> importedItems = new java.util.ArrayList<>();
        int skippedDuplicates = 0;

        for (FastagCsvParser.ParsedFastagRow row : parsed.rows()) {
            if (expenseRepository.existsByVehicleIdAndExternalTxnId(vehicleId, row.externalTxnId())) {
                skippedDuplicates++;
                continue;
            }
            Map<String, String> meta = new LinkedHashMap<>();
            meta.put("plazaName", row.plazaName());
            meta.put("externalTxnId", row.externalTxnId());
            meta.put("importSource", sourceName);
            String title = buildTitle(ExpenseSubtype.FASTAG_TOLL, null, Map.of("tollPlaza", row.plazaName()));

            ExpenseEntryEntity saved = expenseRepository.save(ExpenseEntryEntity.createFastagImported(
                accountId,
                vehicleId,
                serializeMetadata(meta),
                row.amount(),
                row.incurredDate(),
                title,
                "Imported via " + sourceName + " (Txn: " + row.externalTxnId() + ")",
                row.externalTxnId(),
                actorUserId
            ));
            importedItems.add(toResponse(saved));
        }

        auditService.record(
            accountId,
            actorUserId,
            "VEHICLE",
            vehicleId,
            "FASTAG_CSV_IMPORTED",
            "{\"imported\":" + importedItems.size() + ",\"duplicatesSkipped\":" + skippedDuplicates + "}"
        );

        return new FastagImportResponse(
            importedItems.size(),
            skippedDuplicates,
            parsed.skippedInvalidCount(),
            consentId,
            importedItems
        );
    }

    AccountExpenseSummaryResponse getAccountSummary(UUID userId, UUID accountId, Integer year) {
        if (!accountAccessApi.hasAccountAccess(userId, accountId, AccessLevel.READ)) {
            throw DomainException.forbidden("You do not have access to this account");
        }

        List<ExpenseEntryEntity> all = expenseRepository.findAllByAccountIdOrderByIncurredDateDescCreatedAtDesc(accountId)
            .stream()
            .filter(e -> year == null || e.getIncurredDate().getYear() == year)
            .toList();

        BigDecimal totalSpend = BigDecimal.ZERO;
        Map<String, BigDecimal> byCategory = new LinkedHashMap<>();
        Map<String, BigDecimal> byMonth = new LinkedHashMap<>();

        for (ExpenseEntryEntity e : all) {
            totalSpend = totalSpend.add(e.getAmount());
            byCategory.merge(e.getCategory(), e.getAmount(), BigDecimal::add);
            String monthKey = String.format("%04d-%02d", e.getIncurredDate().getYear(), e.getIncurredDate().getMonthValue());
            byMonth.merge(monthKey, e.getAmount(), BigDecimal::add);
        }

        return new AccountExpenseSummaryResponse(
            accountId,
            year,
            totalSpend.setScale(2, RoundingMode.HALF_UP),
            all.size(),
            byCategory,
            byMonth
        );
    }

    private void validateReceipt(UUID vehicleId, UUID receiptDocId) {
        if (receiptDocId != null && !documentAccessApi.isActiveDocumentForVehicle(vehicleId, receiptDocId)) {
            throw DomainException.badRequest("Attached receipt document was not found or is not active for this vehicle");
        }
    }

    private static String buildTitle(
        ExpenseSubtype subtype,
        String providedTitle,
        Map<String, String> metadata
    ) {
        if (providedTitle != null && !providedTitle.isBlank()) {
            String trimmed = providedTitle.trim();
            return trimmed.length() > 150 ? trimmed.substring(0, 150) : trimmed;
        }
        String suffix = null;
        if (metadata != null) {
            for (String key : List.of(
                "itemDetails",
                "violation",
                "serviceType",
                "taxType",
                "tollPlaza",
                "plaza",
                "location",
                "providerName",
                "provider",
                "vendorName",
                "vendor",
                "reason",
                "authority",
                "description"
            )) {
                String candidate = metadata.get(key);
                if (candidate != null && !candidate.isBlank()) {
                    suffix = candidate.trim();
                    break;
                }
            }
        }
        String composed = suffix != null ? subtype.label() + " · " + suffix : subtype.label();
        return composed.length() > 150 ? composed.substring(0, 150) : composed;
    }

    private String serializeMetadata(Map<String, String> metadata) {
        if (metadata == null || metadata.isEmpty()) {
            return null;
        }
        Map<String, String> cleaned = new LinkedHashMap<>();
        metadata.forEach((k, v) -> {
            if (k != null && !k.isBlank() && v != null && !v.isBlank()) {
                cleaned.put(k.trim(), v.trim());
            }
        });
        if (cleaned.isEmpty()) {
            return null;
        }
        try {
            return objectMapper.writeValueAsString(cleaned);
        } catch (JsonProcessingException ex) {
            throw DomainException.badRequest("Invalid expense metadata payload");
        }
    }

    private Map<String, String> deserializeMetadata(String json) {
        if (json == null || json.isBlank()) {
            return Collections.emptyMap();
        }
        try {
            return objectMapper.readValue(json, METADATA_TYPE);
        } catch (JsonProcessingException ex) {
            return Collections.emptyMap();
        }
    }

    private ExpenseResponse toResponse(ExpenseEntryEntity e) {
        return new ExpenseResponse(
            e.getId(),
            e.getAccountId(),
            e.getVehicleId(),
            e.getCategory(),
            e.getExpenseSubtype(),
            e.getPaymentMethod(),
            deserializeMetadata(e.getMetadataJson()),
            e.getSourceType(),
            e.getSourceRefId(),
            e.getExternalTxnId(),
            e.getProvenance(),
            e.getAmount(),
            e.getIncurredDate(),
            e.getTitle(),
            e.getNotes(),
            e.getReceiptDocId(),
            e.getCreatedAt()
        );
    }

    private static ExpenseRecord toRecord(ExpenseEntryEntity e) {
        return new ExpenseRecord(
            e.getId(),
            e.getAccountId(),
            e.getVehicleId(),
            e.getCategory(),
            e.getExpenseSubtype(),
            e.getPaymentMethod(),
            e.getSourceType(),
            e.getSourceRefId(),
            e.getAmount(),
            e.getIncurredDate(),
            e.getTitle()
        );
    }

    record ManualExpenseCommand(
        ExpenseCategory category,
        ExpenseSubtype expenseSubtype,
        PaymentMethod paymentMethod,
        Map<String, String> metadata,
        BigDecimal amount,
        LocalDate incurredDate,
        String title,
        String notes,
        UUID receiptDocId
    ) {
    }

    record ExpenseResponse(
        UUID id,
        UUID accountId,
        UUID vehicleId,
        String category,
        String expenseSubtype,
        String paymentMethod,
        Map<String, String> metadata,
        String sourceType,
        UUID sourceRefId,
        String externalTxnId,
        String provenance,
        BigDecimal amount,
        LocalDate incurredDate,
        String title,
        String notes,
        UUID receiptDocId,
        Instant createdAt
    ) {
    }

    record FastagImportCommand(
        String csvContent,
        String sourceName,
        boolean consentGranted
    ) {
    }

    record FastagImportResponse(
        int importedCount,
        int skippedDuplicatesCount,
        int skippedInvalidCount,
        UUID consentGrantId,
        List<ExpenseResponse> importedItems
    ) {
    }

    record AccountExpenseSummaryResponse(
        UUID accountId,
        Integer year,
        BigDecimal totalSpend,
        int entryCount,
        Map<String, BigDecimal> spendByCategory,
        Map<String, BigDecimal> monthlySpend
    ) {
    }
}
