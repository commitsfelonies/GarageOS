package com.garageos.expenses;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public interface ExpenseReadApi {

    List<ExpenseRecord> listAccountExpenses(UUID accountId);

    List<ExpenseRecord> listVehicleExpenses(UUID vehicleId);

    Map<String, BigDecimal> sumByCategory(List<ExpenseRecord> entries);

    record ExpenseRecord(
        UUID id,
        UUID accountId,
        UUID vehicleId,
        String category,
        String expenseSubtype,
        String paymentMethod,
        String sourceType,
        UUID sourceRefId,
        BigDecimal amount,
        LocalDate incurredDate,
        String title
    ) {
    }
}
