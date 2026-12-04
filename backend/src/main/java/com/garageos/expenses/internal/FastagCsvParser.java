package com.garageos.expenses.internal;

import com.garageos.shared.web.DomainException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

final class FastagCsvParser {

    private static final List<DateTimeFormatter> DATE_FORMATTERS = List.of(
        DateTimeFormatter.ISO_LOCAL_DATE,
        DateTimeFormatter.ofPattern("dd-MM-yyyy"),
        DateTimeFormatter.ofPattern("dd/MM/yyyy"),
        DateTimeFormatter.ofPattern("yyyy/MM/dd"),
        DateTimeFormatter.ofPattern("dd-MMM-yyyy", Locale.ENGLISH),
        DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.ENGLISH)
    );

    private FastagCsvParser() {
    }

    static ParseResult parse(String csvContent) {
        if (csvContent == null || csvContent.isBlank()) {
            throw DomainException.badRequest("CSV content cannot be empty");
        }
        String[] rawLines = csvContent.replace("\r\n", "\n").replace("\r", "\n").split("\n");
        List<List<String>> nonEmptyRows = new ArrayList<>();
        for (String line : rawLines) {
            String trimmed = line.trim();
            if (!trimmed.isEmpty()) {
                nonEmptyRows.add(splitCsvLine(trimmed));
            }
        }
        if (nonEmptyRows.isEmpty()) {
            throw DomainException.badRequest("No rows found in FASTag CSV");
        }

        ColumnMapping mapping = detectColumns(nonEmptyRows.getFirst());
        int startRow = mapping.hasHeader() ? 1 : 0;

        List<ParsedFastagRow> rows = new ArrayList<>();
        int invalidCount = 0;

        for (int i = startRow; i < nonEmptyRows.size(); i++) {
            List<String> cols = nonEmptyRows.get(i);
            if (cols.size() <= Math.max(mapping.amountIdx(), mapping.dateIdx())) {
                invalidCount++;
                continue;
            }
            String txnId = mapping.txnIdIdx() >= 0 && mapping.txnIdIdx() < cols.size()
                ? cols.get(mapping.txnIdIdx()).trim()
                : "";
            String dateRaw = cols.get(mapping.dateIdx()).trim();
            String plaza = mapping.plazaIdx() >= 0 && mapping.plazaIdx() < cols.size()
                ? cols.get(mapping.plazaIdx()).trim()
                : "FASTag Toll Plaza";
            String amountRaw = cols.get(mapping.amountIdx()).trim()
                .replace("INR", "")
                .replace("Rs.", "")
                .replace("₹", "")
                .replace(",", "")
                .trim();

            LocalDate date = parseFlexibleDate(dateRaw);
            BigDecimal amount = parsePositiveAmount(amountRaw);
            if (date == null || amount == null) {
                invalidCount++;
                continue;
            }
            if (txnId.isEmpty()) {
                txnId = "ROW-" + date + "-" + plaza.replaceAll("[^A-Za-z0-9]", "").toUpperCase(Locale.ROOT)
                    + "-" + amount.toPlainString();
            }
            if (txnId.length() > 120) {
                txnId = txnId.substring(0, 120);
            }
            if (plaza.isEmpty()) {
                plaza = "FASTag Toll Plaza";
            }
            rows.add(new ParsedFastagRow(txnId, date, plaza, amount));
        }

        if (rows.isEmpty() && invalidCount > 0) {
            throw DomainException.badRequest(
                "Could not parse any valid toll rows. Expected columns: transaction_id, date, plaza, amount."
            );
        }

        return new ParseResult(rows, invalidCount);
    }

    private static ColumnMapping detectColumns(List<String> firstRow) {
        int txnIdx = -1;
        int dateIdx = -1;
        int plazaIdx = -1;
        int amountIdx = -1;

        for (int i = 0; i < firstRow.size(); i++) {
            String h = firstRow.get(i).trim().toLowerCase(Locale.ROOT);
            if (txnIdx < 0 && (h.contains("txn") || h.contains("transaction") || h.contains("ref") || h.equals("id"))) {
                txnIdx = i;
            } else if (dateIdx < 0 && (h.contains("date") || h.contains("time"))) {
                dateIdx = i;
            } else if (plazaIdx < 0 && (h.contains("plaza") || h.contains("location") || h.contains("toll") || h.contains("description") || h.contains("merchant"))) {
                plazaIdx = i;
            } else if (amountIdx < 0 && (h.contains("amount") || h.contains("debit") || h.contains("fare") || h.contains("value"))) {
                amountIdx = i;
            }
        }

        if (dateIdx >= 0 && amountIdx >= 0) {
            return new ColumnMapping(true, txnIdx, dateIdx, plazaIdx, amountIdx);
        }
        return new ColumnMapping(false, 0, 1, 2, 3);
    }

    private static LocalDate parseFlexibleDate(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String clean = raw.trim();
        if (clean.length() >= 10 && (clean.contains("T") || clean.contains(" "))) {
            String datePart = clean.split("[T ]")[0];
            LocalDate fromPart = tryParseDate(datePart);
            if (fromPart != null) {
                return fromPart;
            }
        }
        return tryParseDate(clean);
    }

    private static LocalDate tryParseDate(String candidate) {
        for (DateTimeFormatter fmt : DATE_FORMATTERS) {
            try {
                return LocalDate.parse(candidate, fmt);
            } catch (DateTimeParseException ignored) {
                // try next format
            }
        }
        return null;
    }

    private static BigDecimal parsePositiveAmount(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            BigDecimal val = new BigDecimal(raw).setScale(2, RoundingMode.HALF_UP);
            return val.compareTo(BigDecimal.ZERO) > 0 ? val : null;
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private static List<String> splitCsvLine(String line) {
        List<String> cells = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean inQuotes = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == '"') {
                if (inQuotes && i + 1 < line.length() && line.charAt(i + 1) == '"') {
                    current.append('"');
                    i++;
                } else {
                    inQuotes = !inQuotes;
                }
            } else if (c == ',' && !inQuotes) {
                cells.add(current.toString());
                current.setLength(0);
            } else {
                current.append(c);
            }
        }
        cells.add(current.toString());
        return cells;
    }

    private record ColumnMapping(boolean hasHeader, int txnIdIdx, int dateIdx, int plazaIdx, int amountIdx) {
    }

    record ParsedFastagRow(String externalTxnId, LocalDate incurredDate, String plazaName, BigDecimal amount) {
    }

    record ParseResult(List<ParsedFastagRow> rows, int skippedInvalidCount) {
    }
}
