package com.garageos.expenses.internal;

import com.garageos.expenses.ExpenseCategory;
import com.garageos.expenses.ExpenseSubtype;
import com.garageos.expenses.PaymentMethod;
import com.garageos.shared.security.SecurityUtils;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
class ExpenseController {

    private final ExpenseService expenseService;

    ExpenseController(ExpenseService expenseService) {
        this.expenseService = expenseService;
    }

    @GetMapping("/vehicles/{vehicleId}/expenses")
    @PreAuthorize("@vehicleGuard.canAccess(#vehicleId, 'READ')")
    List<ExpenseService.ExpenseResponse> listVehicleExpenses(
        @PathVariable UUID vehicleId,
        @RequestParam(required = false) ExpenseCategory category
    ) {
        return expenseService.getVehicleExpenses(vehicleId, category);
    }

    @PostMapping("/vehicles/{vehicleId}/expenses")
    @PreAuthorize("@vehicleGuard.canAccess(#vehicleId, 'WRITE')")
    ResponseEntity<ExpenseService.ExpenseResponse> createManualExpense(
        @PathVariable UUID vehicleId,
        @Valid @RequestBody UpsertExpenseRequest request
    ) {
        ExpenseService.ExpenseResponse created = expenseService.createManualExpense(
            SecurityUtils.requireCurrentUserId(),
            vehicleId,
            toCommand(request)
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PatchMapping("/vehicles/{vehicleId}/expenses/{expenseId}")
    @PreAuthorize("@vehicleGuard.canAccess(#vehicleId, 'WRITE')")
    ExpenseService.ExpenseResponse updateManualExpense(
        @PathVariable UUID vehicleId,
        @PathVariable UUID expenseId,
        @Valid @RequestBody UpsertExpenseRequest request
    ) {
        return expenseService.updateManualExpense(vehicleId, expenseId, toCommand(request));
    }

    @DeleteMapping("/vehicles/{vehicleId}/expenses/{expenseId}")
    @PreAuthorize("@vehicleGuard.canAccess(#vehicleId, 'WRITE')")
    ResponseEntity<Void> deleteManualExpense(
        @PathVariable UUID vehicleId,
        @PathVariable UUID expenseId
    ) {
        expenseService.deleteManualExpense(vehicleId, expenseId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/vehicles/{vehicleId}/expenses/import-fastag")
    @PreAuthorize("@vehicleGuard.canAccess(#vehicleId, 'WRITE')")
    ExpenseService.FastagImportResponse importFastagCsv(
        @PathVariable UUID vehicleId,
        @Valid @RequestBody FastagCsvImportRequest request
    ) {
        return expenseService.importFastagCsv(
            SecurityUtils.requireCurrentUserId(),
            vehicleId,
            new ExpenseService.FastagImportCommand(
                request.csvContent(),
                request.sourceName(),
                Boolean.TRUE.equals(request.consentGranted())
            )
        );
    }

    @GetMapping("/accounts/{accountId}/expenses/summary")
    ExpenseService.AccountExpenseSummaryResponse getAccountSummary(
        @PathVariable UUID accountId,
        @RequestParam(required = false) Integer year
    ) {
        return expenseService.getAccountSummary(SecurityUtils.requireCurrentUserId(), accountId, year);
    }

    private static ExpenseService.ManualExpenseCommand toCommand(UpsertExpenseRequest req) {
        return new ExpenseService.ManualExpenseCommand(
            req.category(),
            req.expenseSubtype(),
            req.paymentMethod(),
            req.metadata(),
            req.amount(),
            req.incurredDate(),
            req.title(),
            req.notes(),
            req.receiptDocId()
        );
    }

    record UpsertExpenseRequest(
        ExpenseCategory category,
        ExpenseSubtype expenseSubtype,
        PaymentMethod paymentMethod,
        Map<String, String> metadata,
        @NotNull @DecimalMin("0.00") BigDecimal amount,
        @NotNull LocalDate incurredDate,
        @Size(max = 150) String title,
        @Size(max = 2000) String notes,
        UUID receiptDocId
    ) {
    }

    record FastagCsvImportRequest(
        @jakarta.validation.constraints.NotBlank @Size(max = 500_000) String csvContent,
        @Size(max = 100) String sourceName,
        @NotNull Boolean consentGranted
    ) {
    }
}
