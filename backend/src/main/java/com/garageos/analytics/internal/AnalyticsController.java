package com.garageos.analytics.internal;

import com.garageos.shared.security.SecurityUtils;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Set;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/analytics")
class AnalyticsController {

    private final AnalyticsService analyticsService;

    AnalyticsController(AnalyticsService analyticsService) {
        this.analyticsService = analyticsService;
    }

    @GetMapping("/dashboard")
    AnalyticsService.DashboardResponse getDashboard(
        @RequestParam UUID accountId,
        @RequestParam(defaultValue = "monthly") String period
    ) {
        return analyticsService.getDashboard(SecurityUtils.requireCurrentUserId(), accountId, period);
    }

    @GetMapping("/vehicles/{vehicleId}/tco")
    @PreAuthorize("@vehicleGuard.canAccess(#vehicleId, 'READ')")
    AnalyticsService.VehicleTcoResponse getVehicleTco(@PathVariable UUID vehicleId) {
        return analyticsService.getVehicleTco(vehicleId);
    }

    @GetMapping("/vehicles/{vehicleId}/health-score")
    @PreAuthorize("@vehicleGuard.canAccess(#vehicleId, 'READ')")
    VehicleHealthScoreCalculator.VehicleHealthScoreResponse getVehicleHealthScore(@PathVariable UUID vehicleId) {
        return analyticsService.getVehicleHealthScore(vehicleId);
    }

    @GetMapping("/vehicles/compare")
    List<AnalyticsService.VehicleComparisonRow> compareVehicles(
        @RequestParam UUID accountId,
        @RequestParam(required = false) Set<UUID> vehicleIds
    ) {
        return analyticsService.compareVehicles(SecurityUtils.requireCurrentUserId(), accountId, vehicleIds);
    }

    @GetMapping(value = "/fleet/{accountId}/expenses.csv", produces = "text/csv")
    ResponseEntity<String> exportFleetExpensesCsv(@PathVariable UUID accountId) {
        String csv = analyticsService.exportFleetExpensesCsv(SecurityUtils.requireCurrentUserId(), accountId);
        return ResponseEntity.ok()
            .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"garageos-fleet-expenses.csv\"")
            .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
            .body(csv);
    }

    @GetMapping(
        value = "/fleet/{accountId}/expenses.xlsx",
        produces = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
    )
    ResponseEntity<byte[]> exportFleetExpensesXlsx(@PathVariable UUID accountId) {
        byte[] bytes = analyticsService.exportFleetExpensesXlsx(SecurityUtils.requireCurrentUserId(), accountId);
        return ResponseEntity.ok()
            .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"garageos-fleet-expenses.xlsx\"")
            .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
            .body(bytes);
    }

    @GetMapping(value = "/fleet/{accountId}/report.pdf", produces = MediaType.APPLICATION_PDF_VALUE)
    ResponseEntity<byte[]> exportFleetReportPdf(@PathVariable UUID accountId) {
        byte[] bytes = analyticsService.exportFleetPdfReport(SecurityUtils.requireCurrentUserId(), accountId);
        return ResponseEntity.ok()
            .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"garageos-fleet-report.pdf\"")
            .contentType(MediaType.APPLICATION_PDF)
            .body(bytes);
    }

    @GetMapping(value = "/accounts/{accountId}/export.zip", produces = "application/zip")
    ResponseEntity<byte[]> exportAccountDataZip(@PathVariable UUID accountId) {
        byte[] bytes = analyticsService.exportAccountDataZip(SecurityUtils.requireCurrentUserId(), accountId);
        return ResponseEntity.ok()
            .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"garageos-account-export.zip\"")
            .contentType(MediaType.parseMediaType("application/zip"))
            .body(bytes);
    }
}
