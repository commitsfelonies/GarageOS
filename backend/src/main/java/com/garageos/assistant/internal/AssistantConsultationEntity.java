package com.garageos.assistant.internal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "assistant_consultations")
class AssistantConsultationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "account_id", nullable = false)
    private UUID accountId;

    @Column(name = "vehicle_id", nullable = false)
    private UUID vehicleId;

    @Column(name = "user_id")
    private UUID userId;

    @Column(name = "symptom_query", nullable = false, columnDefinition = "TEXT")
    private String symptomQuery;

    @Column(name = "response_summary", nullable = false, columnDefinition = "TEXT")
    private String responseSummary;

    @Column(name = "possible_causes_json", nullable = false, columnDefinition = "TEXT")
    private String possibleCausesJson;

    @Column(name = "recommended_checks_json", nullable = false, columnDefinition = "TEXT")
    private String recommendedChecksJson;

    @Column(nullable = false, length = 20)
    private String urgency;

    @Column(name = "provider_mode", nullable = false, length = 30)
    private String providerMode;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    protected AssistantConsultationEntity() {
    }

    AssistantConsultationEntity(
        UUID accountId,
        UUID vehicleId,
        UUID userId,
        String symptomQuery,
        String responseSummary,
        String possibleCausesJson,
        String recommendedChecksJson,
        String urgency,
        String providerMode
    ) {
        this.accountId = accountId;
        this.vehicleId = vehicleId;
        this.userId = userId;
        this.symptomQuery = symptomQuery;
        this.responseSummary = responseSummary;
        this.possibleCausesJson = possibleCausesJson;
        this.recommendedChecksJson = recommendedChecksJson;
        this.urgency = urgency;
        this.providerMode = providerMode;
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

    String getSymptomQuery() {
        return symptomQuery;
    }

    String getResponseSummary() {
        return responseSummary;
    }

    String getPossibleCausesJson() {
        return possibleCausesJson;
    }

    String getRecommendedChecksJson() {
        return recommendedChecksJson;
    }

    String getUrgency() {
        return urgency;
    }

    String getProviderMode() {
        return providerMode;
    }

    Instant getCreatedAt() {
        return createdAt;
    }
}
