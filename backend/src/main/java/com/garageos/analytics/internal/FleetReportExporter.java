package com.garageos.analytics.internal;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.garageos.compliance.ComplianceReadApi;
import com.garageos.expenses.ExpenseReadApi;
import com.garageos.fuel.FuelReadApi;
import com.garageos.garage.VehicleAccessApi;
import com.garageos.maintenance.MaintenanceReadApi;
import com.garageos.obd.ObdReadApi;
import com.garageos.reminders.ReminderReadApi;
import com.garageos.shared.audit.AuditService;
import com.garageos.shared.consent.ConsentService;
import com.garageos.trips.TripReadApi;
import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFFont;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

final class FleetReportExporter {

    private FleetReportExporter() {
    }

    static byte[] toExcelWorkbook(
        AnalyticsService.DashboardResponse dashboard,
        List<ExpenseReadApi.ExpenseRecord> expenses,
        Map<UUID, VehicleAccessApi.VehicleSummary> vehiclesById
    ) {
        try (XSSFWorkbook workbook = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            CellStyle headerStyle = workbook.createCellStyle();
            XSSFFont headerFont = workbook.createFont();
            headerFont.setBold(true);
            headerStyle.setFont(headerFont);

            Sheet summarySheet = workbook.createSheet("Fleet Summary & Health");
            String[] summaryHeaders = {
                "Vehicle",
                "Registration",
                "Driver",
                "Odometer (km)",
                "Trips",
                "Trip Distance (km)",
                "Total Spend",
                "Cost / km",
                "Health Score",
                "Compliance Score",
                "Mechanical Score"
            };
            Row shHeader = summarySheet.createRow(0);
            for (int i = 0; i < summaryHeaders.length; i++) {
                Cell cell = shHeader.createCell(i);
                cell.setCellValue(summaryHeaders[i]);
                cell.setCellStyle(headerStyle);
            }

            int r = 1;
            for (AnalyticsService.VehicleComparisonRow row : dashboard.vehicleComparison()) {
                Row xRow = summarySheet.createRow(r++);
                xRow.createCell(0).setCellValue(safeExcelText(row.displayName()));
                xRow.createCell(1).setCellValue(safeExcelText(row.registrationNumber()));
                xRow.createCell(2).setCellValue(safeExcelText(row.assignedUserName() != null ? row.assignedUserName() : "Unassigned"));
                xRow.createCell(3).setCellValue(row.currentOdometer());
                xRow.createCell(4).setCellValue(row.tripsLoggedCount());
                xRow.createCell(5).setCellValue(row.tripDistanceKm());
                xRow.createCell(6).setCellValue(row.totalSpend().doubleValue());
                xRow.createCell(7).setCellValue(row.costPerKm() != null ? row.costPerKm().doubleValue() : 0.0);
                xRow.createCell(8).setCellValue(row.healthScore());
                xRow.createCell(9).setCellValue(row.complianceScore());
                xRow.createCell(10).setCellValue(row.mechanicalScore());
            }

            Sheet ledgerSheet = workbook.createSheet("Expense Ledger");
            String[] ledgerHeaders = {"Date", "Vehicle", "Registration", "Category", "Subtype", "Source", "Title", "Amount"};
            Row lhHeader = ledgerSheet.createRow(0);
            for (int i = 0; i < ledgerHeaders.length; i++) {
                Cell cell = lhHeader.createCell(i);
                cell.setCellValue(ledgerHeaders[i]);
                cell.setCellStyle(headerStyle);
            }

            int er = 1;
            for (ExpenseReadApi.ExpenseRecord exp : expenses) {
                VehicleAccessApi.VehicleSummary v = vehiclesById.get(exp.vehicleId());
                Row xRow = ledgerSheet.createRow(er++);
                xRow.createCell(0).setCellValue(exp.incurredDate().toString());
                xRow.createCell(1).setCellValue(safeExcelText(v != null ? v.displayName() : ""));
                xRow.createCell(2).setCellValue(safeExcelText(v != null ? v.registrationNumber() : ""));
                xRow.createCell(3).setCellValue(exp.category());
                xRow.createCell(4).setCellValue(exp.expenseSubtype() != null ? exp.expenseSubtype() : "");
                xRow.createCell(5).setCellValue(exp.sourceType());
                xRow.createCell(6).setCellValue(safeExcelText(exp.title()));
                xRow.createCell(7).setCellValue(exp.amount().doubleValue());
            }

            for (int i = 0; i < summaryHeaders.length; i++) {
                summarySheet.setColumnWidth(i, 4800);
            }
            for (int i = 0; i < ledgerHeaders.length; i++) {
                ledgerSheet.setColumnWidth(i, 4800);
            }

            workbook.write(out);
            return out.toByteArray();
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to build Excel export", ex);
        }
    }

    static byte[] toPdfReport(
        AnalyticsService.DashboardResponse dashboard,
        List<ExpenseReadApi.ExpenseRecord> expenses,
        Map<UUID, VehicleAccessApi.VehicleSummary> vehiclesById
    ) {
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Document doc = new Document(PageSize.A4, 36, 36, 36, 36);
            PdfWriter.getInstance(doc, out);
            doc.open();

            Font titleFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 16, Color.DARK_GRAY);
            Font sectionFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 11, Color.DARK_GRAY);
            Font bodyFont = FontFactory.getFont(FontFactory.HELVETICA, 9, Color.BLACK);
            Font mutedFont = FontFactory.getFont(FontFactory.HELVETICA_OBLIQUE, 8, Color.GRAY);

            doc.add(new Paragraph("GarageOS Fleet & Ownership Report", titleFont));
            doc.add(new Paragraph(
                "Generated: " + Instant.now()
                    + " | Active Vehicles: " + dashboard.activeVehiclesCount()
                    + " | Total Ownership Spend: " + dashboard.totalOwnershipSpend().setScale(2, RoundingMode.HALF_UP)
                    + " | Tracked Distance: " + dashboard.totalFleetDistance() + " km",
                bodyFont
            ));
            doc.add(new Paragraph(" ", bodyFont));

            doc.add(new Paragraph("Vehicle Comparison & Health Summary", sectionFont));
            PdfPTable vehicleTable = new PdfPTable(new float[]{2.5f, 1.8f, 1.5f, 1.5f, 1.3f, 1.4f});
            vehicleTable.setWidthPercentage(100);
            vehicleTable.setSpacingBefore(6);
            for (String h : List.of("Vehicle", "Reg No", "Odometer", "Spend", "Health", "Trips")) {
                PdfPCell c = new PdfPCell(new Phrase(h, sectionFont));
                c.setBackgroundColor(new Color(230, 240, 245));
                vehicleTable.addCell(c);
            }
            for (AnalyticsService.VehicleComparisonRow row : dashboard.vehicleComparison()) {
                vehicleTable.addCell(new Phrase(row.displayName(), bodyFont));
                vehicleTable.addCell(new Phrase(row.registrationNumber(), bodyFont));
                vehicleTable.addCell(new Phrase(row.currentOdometer() + " km", bodyFont));
                vehicleTable.addCell(new Phrase(row.totalSpend().setScale(2, RoundingMode.HALF_UP).toString(), bodyFont));
                vehicleTable.addCell(new Phrase(row.healthScore() + "/100", bodyFont));
                vehicleTable.addCell(new Phrase(String.valueOf(row.tripsLoggedCount()), bodyFont));
            }
            doc.add(vehicleTable);
            doc.add(new Paragraph(" ", bodyFont));

            doc.add(new Paragraph("Recent Unified Expense Ledger Entries (up to 40 shown)", sectionFont));
            PdfPTable expTable = new PdfPTable(new float[]{1.4f, 2.0f, 1.5f, 3.2f, 1.3f});
            expTable.setWidthPercentage(100);
            expTable.setSpacingBefore(6);
            for (String h : List.of("Date", "Vehicle", "Category", "Title", "Amount")) {
                PdfPCell c = new PdfPCell(new Phrase(h, sectionFont));
                c.setBackgroundColor(new Color(230, 240, 245));
                expTable.addCell(c);
            }
            int shown = 0;
            for (ExpenseReadApi.ExpenseRecord exp : expenses) {
                if (shown++ >= 40) {
                    break;
                }
                VehicleAccessApi.VehicleSummary v = vehiclesById.get(exp.vehicleId());
                expTable.addCell(new Phrase(exp.incurredDate().toString(), bodyFont));
                expTable.addCell(new Phrase(v != null ? v.displayName() : "", bodyFont));
                expTable.addCell(new Phrase(exp.category(), bodyFont));
                expTable.addCell(new Phrase(exp.title(), bodyFont));
                expTable.addCell(new Phrase(exp.amount().setScale(2, RoundingMode.HALF_UP).toString(), bodyFont));
            }
            doc.add(expTable);
            doc.add(new Paragraph(" ", bodyFont));
            doc.add(new Paragraph(
                "Note: Vehicle Health Scores and Ownership Forecasts combine owner-entered records and telemetry heuristics; they are informational only and do not replace certified mechanical inspections.",
                mutedFont
            ));

            doc.close();
            return out.toByteArray();
        } catch (DocumentException | IOException ex) {
            throw new IllegalStateException("Failed to build PDF report", ex);
        }
    }

    static byte[] toAccountPortabilityZip(
        ObjectMapper objectMapper,
        UUID accountId,
        AnalyticsService.DashboardResponse dashboard,
        String expensesCsv,
        List<VehicleAccessApi.VehicleSummary> vehicles,
        List<ExpenseReadApi.ExpenseRecord> expenses,
        List<FuelReadApi.FuelLogExportRecord> fuelLogs,
        List<MaintenanceReadApi.MaintenanceExportRecord> maintenanceRecords,
        List<TripReadApi.TripExportRecord> trips,
        List<ReminderReadApi.ReminderExportRecord> reminders,
        List<ComplianceReadApi.ComplianceExportBundle> complianceRecords,
        List<ObdReadApi.ObdExportRecord> obdSnapshots,
        List<ConsentService.ConsentGrantRecord> consents,
        List<AuditService.AuditEntry> auditEntries
    ) {
        try (ByteArrayOutputStream out = new ByteArrayOutputStream(); ZipOutputStream zip = new ZipOutputStream(out)) {
            Map<String, Object> manifest = new LinkedHashMap<>();
            manifest.put("exportedAt", Instant.now().toString());
            manifest.put("accountId", accountId);
            manifest.put("vehicleCount", vehicles.size());
            manifest.put("expenseCount", expenses.size());
            manifest.put("fuelLogCount", fuelLogs.size());
            manifest.put("maintenanceCount", maintenanceRecords.size());
            manifest.put("tripCount", trips.size());
            manifest.put("reminderCount", reminders.size());
            manifest.put("obdSnapshotCount", obdSnapshots.size());
            manifest.put("consentRecordCount", consents.size());
            manifest.put("auditLogCount", auditEntries.size());

            writeZipEntry(zip, "manifest.json", objectMapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(manifest));
            writeZipEntry(zip, "dashboard_summary.json", objectMapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(dashboard));
            writeZipEntry(zip, "vehicles.json", objectMapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(vehicles));
            writeZipEntry(zip, "expenses.json", objectMapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(expenses));
            writeZipEntry(zip, "expenses.csv", expensesCsv.getBytes(StandardCharsets.UTF_8));
            writeZipEntry(zip, "fuel_logs.json", objectMapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(fuelLogs));
            writeZipEntry(zip, "maintenance_records.json", objectMapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(maintenanceRecords));
            writeZipEntry(zip, "trips.json", objectMapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(trips));
            writeZipEntry(zip, "reminders.json", objectMapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(reminders));
            writeZipEntry(zip, "compliance_records.json", objectMapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(complianceRecords));
            writeZipEntry(zip, "obd_telemetry.json", objectMapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(obdSnapshots));
            writeZipEntry(zip, "consent_grants.json", objectMapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(consents));
            writeZipEntry(zip, "audit_logs.json", objectMapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(auditEntries));

            zip.finish();
            return out.toByteArray();
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to build portability ZIP archive", ex);
        }
    }

    private static void writeZipEntry(ZipOutputStream zip, String name, byte[] content) throws IOException {
        zip.putNextEntry(new ZipEntry(name));
        zip.write(content);
        zip.closeEntry();
    }

    private static String safeExcelText(String raw) {
        if (raw == null) {
            return "";
        }
        return (!raw.isEmpty() && "=+-@\t\r".indexOf(raw.charAt(0)) >= 0) ? "'" + raw : raw;
    }
}
