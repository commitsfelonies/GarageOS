package com.garageos.assistant.internal;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.garageos.fuel.FuelReadApi;
import com.garageos.garage.VehicleAccessApi;
import com.garageos.maintenance.MaintenanceReadApi;
import com.garageos.obd.ObdReadApi;
import com.garageos.reminders.ReminderReadApi;
import com.garageos.shared.web.DomainException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
class AssistantService {

    static final String DISCLAIMER =
        "Informational guidance only: possible causes are inferred from logged history and telemetry heuristics and do NOT constitute a mechanical diagnosis or safety inspection.";

    private static final TypeReference<List<String>> STRING_LIST_TYPE = new TypeReference<>() {
    };

    private final AssistantConsultationRepository repository;
    private final VehicleAccessApi vehicleAccessApi;
    private final MaintenanceReadApi maintenanceReadApi;
    private final FuelReadApi fuelReadApi;
    private final ReminderReadApi reminderReadApi;
    private final ObdReadApi obdReadApi;
    private final AiAssistantGateway aiGateway;
    private final ObjectMapper objectMapper;

    AssistantService(
        AssistantConsultationRepository repository,
        VehicleAccessApi vehicleAccessApi,
        MaintenanceReadApi maintenanceReadApi,
        FuelReadApi fuelReadApi,
        ReminderReadApi reminderReadApi,
        ObdReadApi obdReadApi,
        AiAssistantGateway aiGateway,
        ObjectMapper objectMapper
    ) {
        this.repository = repository;
        this.vehicleAccessApi = vehicleAccessApi;
        this.maintenanceReadApi = maintenanceReadApi;
        this.fuelReadApi = fuelReadApi;
        this.reminderReadApi = reminderReadApi;
        this.obdReadApi = obdReadApi;
        this.aiGateway = aiGateway;
        this.objectMapper = objectMapper;
    }

    List<ConsultationResponse> listHistory(UUID vehicleId) {
        return repository.findAllByVehicleIdOrderByCreatedAtDesc(vehicleId).stream()
            .map(this::toResponse)
            .toList();
    }

    @Transactional
    ConsultationResponse consult(UUID actorUserId, UUID vehicleId, String symptomQuery) {
        VehicleAccessApi.VehicleSpecs specs = vehicleAccessApi.findVehicleSpecs(vehicleId)
            .orElseThrow(() -> DomainException.notFound("Vehicle not found"));

        MaintenanceReadApi.VehicleMaintenanceSnapshot maint = maintenanceReadApi.getVehicleMaintenanceSnapshot(vehicleId);
        FuelReadApi.FuelIntelligenceSummary fuel = fuelReadApi.getFuelIntelligenceSummary(vehicleId);
        ReminderReadApi.VehicleReminderSummary rem = reminderReadApi.summarizeVehicleReminders(vehicleId);
        ObdReadApi.ObdSnapshotSummary obd = obdReadApi.getLatestSnapshotSummary(vehicleId).orElse(null);

        HeuristicDiagnosticEngine.DiagnosticOutcome heuristic =
            HeuristicDiagnosticEngine.evaluate(symptomQuery, specs, maint, fuel, rem, obd);

        // Build strictly PII-stripped anonymized context for external LLM (never includes reg no, VIN, user email, or name)
        String anonymizedContext = String.format(
            "Vehicle=%d %s %s (%s, %s), Odometer=%dkm, FuelAnomalies=%d, DueReminders=%d, LatestObdDtcs=%s",
            specs.manufacturingYear(),
            specs.manufacturer(),
            specs.model(),
            specs.fuelType(),
            specs.transmission(),
            specs.currentOdometer(),
            fuel.anomalyCount(),
            rem.dueMaintenanceCount(),
            obd != null && obd.dtcCodes() != null ? obd.dtcCodes() : List.of()
        );

        Optional<String> llmText = aiGateway.consultExternalLlm(anonymizedContext, symptomQuery.trim());
        String summary = llmText.orElse(heuristic.summary());
        String providerMode = llmText.isPresent() ? "CONFIGURED_LLM" : "RULE_BASED_HEURISTIC";

        String causesJson;
        String checksJson;
        try {
            causesJson = objectMapper.writeValueAsString(heuristic.possibleCauses());
            checksJson = objectMapper.writeValueAsString(heuristic.recommendedChecks());
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Failed to serialize consultation lists", ex);
        }

        AssistantConsultationEntity saved = repository.save(new AssistantConsultationEntity(
            specs.accountId(),
            vehicleId,
            actorUserId,
            symptomQuery.trim(),
            summary,
            causesJson,
            checksJson,
            heuristic.urgency(),
            providerMode
        ));

        return toResponse(saved);
    }

    private ConsultationResponse toResponse(AssistantConsultationEntity e) {
        return new ConsultationResponse(
            e.getId(),
            e.getVehicleId(),
            e.getSymptomQuery(),
            e.getResponseSummary(),
            deserializeList(e.getPossibleCausesJson()),
            deserializeList(e.getRecommendedChecksJson()),
            e.getUrgency(),
            e.getProviderMode(),
            true,
            DISCLAIMER,
            e.getCreatedAt()
        );
    }

    private List<String> deserializeList(String json) {
        try {
            return objectMapper.readValue(json, STRING_LIST_TYPE);
        } catch (JsonProcessingException ex) {
            return List.of();
        }
    }

    record ConsultationResponse(
        UUID id,
        UUID vehicleId,
        String symptomQuery,
        String summary,
        List<String> possibleCauses,
        List<String> recommendedChecks,
        String urgency,
        String providerMode,
        boolean piiStripped,
        String disclaimer,
        Instant createdAt
    ) {
    }
}
