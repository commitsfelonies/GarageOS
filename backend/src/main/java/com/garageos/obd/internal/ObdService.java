package com.garageos.obd.internal;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.garageos.garage.VehicleAccessApi;
import com.garageos.obd.ObdAdapterType;
import com.garageos.obd.ObdReadApi;
import com.garageos.shared.audit.AuditService;
import com.garageos.shared.web.DomainException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
class ObdService implements ObdReadApi {

    private static final TypeReference<List<String>> STRING_LIST_TYPE = new TypeReference<>() {
    };

    private final ObdTelemetryRepository repository;
    private final VehicleAccessApi vehicleAccessApi;
    private final AuditService auditService;
    private final ObjectMapper objectMapper;

    ObdService(
        ObdTelemetryRepository repository,
        VehicleAccessApi vehicleAccessApi,
        AuditService auditService,
        ObjectMapper objectMapper
    ) {
        this.repository = repository;
        this.vehicleAccessApi = vehicleAccessApi;
        this.auditService = auditService;
        this.objectMapper = objectMapper;
    }

    @Override
    public Optional<ObdSnapshotSummary> getLatestSnapshotSummary(UUID vehicleId) {
        return repository.findTopByVehicleIdOrderByCapturedAtDescCreatedAtDesc(vehicleId)
            .map(e -> new ObdSnapshotSummary(
                e.getId(),
                e.getCapturedAt(),
                e.getRpm(),
                e.getCoolantTempC(),
                e.getBatteryVoltage(),
                e.getEngineLoadPct(),
                e.getOdometerKm(),
                deserializeCodes(e.getDtcCodesJson())
            ));
    }

    @Override
    public List<ObdExportRecord> listSnapshotsForExport(UUID vehicleId) {
        return repository.findAllByVehicleIdOrderByCapturedAtDescCreatedAtDesc(vehicleId).stream()
            .map(e -> new ObdExportRecord(
                e.getId(),
                e.getVehicleId(),
                e.getSourceAdapter(),
                e.getCapturedAt(),
                e.getRpm(),
                e.getCoolantTempC(),
                e.getBatteryVoltage(),
                e.getEngineLoadPct(),
                e.getSpeedKmh(),
                e.getOdometerKm(),
                deserializeCodes(e.getDtcCodesJson()),
                e.getNotes()
            ))
            .toList();
    }

    List<ObdSnapshotResponse> listSnapshots(UUID vehicleId) {
        return repository.findAllByVehicleIdOrderByCapturedAtDescCreatedAtDesc(vehicleId).stream()
            .map(this::toResponse)
            .toList();
    }

    @Transactional
    ObdSnapshotResponse recordSnapshot(UUID actorUserId, UUID vehicleId, RecordObdCommand cmd) {
        UUID accountId = vehicleAccessApi.findAccountIdForVehicle(vehicleId)
            .orElseThrow(() -> DomainException.notFound("Vehicle not found"));

        List<String> normalizedCodes = normalizeCodes(cmd.dtcCodes());
        String codesJson;
        try {
            codesJson = objectMapper.writeValueAsString(normalizedCodes);
        } catch (JsonProcessingException ex) {
            throw DomainException.badRequest("Invalid DTC codes payload");
        }

        Instant capturedAt = cmd.capturedAt() != null ? cmd.capturedAt() : Instant.now();
        ObdAdapterType adapter = cmd.sourceAdapter() != null ? cmd.sourceAdapter() : ObdAdapterType.MANUAL_SCANNER;

        ObdTelemetryEntity saved = repository.save(new ObdTelemetryEntity(
            vehicleId,
            adapter,
            capturedAt,
            cmd.rpm(),
            cmd.coolantTempC(),
            cmd.batteryVoltage(),
            cmd.engineLoadPct(),
            cmd.speedKmh(),
            cmd.odometerKm(),
            codesJson,
            cmd.notes() != null && !cmd.notes().isBlank() ? cmd.notes().trim() : null,
            actorUserId
        ));

        if (cmd.odometerKm() != null && cmd.odometerKm() > 0) {
            vehicleAccessApi.syncOdometerFromSource(
                vehicleId,
                cmd.odometerKm(),
                "MANUAL",
                saved.getId(),
                actorUserId,
                capturedAt
            );
        }

        auditService.record(
            accountId,
            actorUserId,
            "OBD_TELEMETRY",
            saved.getId(),
            "OBD_SCAN_RECORDED",
            "{\"adapter\":\"" + adapter.name() + "\",\"dtcCount\":" + normalizedCodes.size() + "}"
        );

        return toResponse(saved);
    }

    @Transactional
    void deleteSnapshot(UUID actorUserId, UUID vehicleId, UUID snapshotId) {
        ObdTelemetryEntity entity = repository.findByIdAndVehicleId(snapshotId, vehicleId)
            .orElseThrow(() -> DomainException.notFound("OBD snapshot not found"));
        repository.delete(entity);
        vehicleAccessApi.findAccountIdForVehicle(vehicleId).ifPresent(accountId ->
            auditService.record(accountId, actorUserId, "OBD_TELEMETRY", snapshotId, "OBD_SCAN_DELETED", null)
        );
    }

    private ObdSnapshotResponse toResponse(ObdTelemetryEntity e) {
        List<String> codes = deserializeCodes(e.getDtcCodesJson());
        List<DtcCatalog.DecodedDtc> decoded = codes.stream().map(DtcCatalog::decode).toList();
        return new ObdSnapshotResponse(
            e.getId(),
            e.getVehicleId(),
            e.getSourceAdapter(),
            e.getCapturedAt(),
            e.getRpm(),
            e.getCoolantTempC(),
            e.getBatteryVoltage(),
            e.getEngineLoadPct(),
            e.getSpeedKmh(),
            e.getOdometerKm(),
            codes,
            decoded,
            e.getNotes(),
            e.getCreatedAt()
        );
    }

    private List<String> deserializeCodes(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            return objectMapper.readValue(json, STRING_LIST_TYPE);
        } catch (JsonProcessingException ex) {
            return List.of();
        }
    }

    private static List<String> normalizeCodes(List<String> rawCodes) {
        if (rawCodes == null || rawCodes.isEmpty()) {
            return List.of();
        }
        Set<String> unique = new LinkedHashSet<>();
        for (String item : rawCodes) {
            if (item == null || item.isBlank()) {
                continue;
            }
            for (String token : item.split("[,\\s]+")) {
                String clean = token.trim().toUpperCase(Locale.ROOT);
                if (!clean.isEmpty() && clean.matches("[PCBU][0-9A-F]{4}")) {
                    unique.add(clean);
                }
            }
        }
        return List.copyOf(unique);
    }

    record RecordObdCommand(
        ObdAdapterType sourceAdapter,
        Instant capturedAt,
        Integer rpm,
        Integer coolantTempC,
        BigDecimal batteryVoltage,
        Integer engineLoadPct,
        Integer speedKmh,
        Long odometerKm,
        List<String> dtcCodes,
        String notes
    ) {
    }

    record ObdSnapshotResponse(
        UUID id,
        UUID vehicleId,
        ObdAdapterType sourceAdapter,
        Instant capturedAt,
        Integer rpm,
        Integer coolantTempC,
        BigDecimal batteryVoltage,
        Integer engineLoadPct,
        Integer speedKmh,
        Long odometerKm,
        List<String> dtcCodes,
        List<DtcCatalog.DecodedDtc> decodedDtcs,
        String notes,
        Instant createdAt
    ) {
    }
}
