package com.garageos.catalogue.internal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "missing_3d_model_requests")
class Missing3dModelRequestEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, length = 100)
    private String manufacturer;

    @Column(nullable = false, length = 100)
    private String model;

    @Column(nullable = false, length = 100)
    private String generation = "";

    @Column(name = "body_style", nullable = false, length = 30)
    private String bodyStyle = "OTHER";

    @Column(name = "request_count", nullable = false)
    private int requestCount = 1;

    @Column(name = "last_requested_at", nullable = false)
    private Instant lastRequestedAt = Instant.now();

    protected Missing3dModelRequestEntity() {
    }

    Missing3dModelRequestEntity(String manufacturer, String model, String generation, String bodyStyle) {
        this.manufacturer = manufacturer.trim();
        this.model = model.trim();
        this.generation = generation != null ? generation.trim() : "";
        this.bodyStyle = bodyStyle != null && !bodyStyle.isBlank() ? bodyStyle.trim() : "OTHER";
    }

    void incrementRequest() {
        this.requestCount++;
        this.lastRequestedAt = Instant.now();
    }

    UUID getId() {
        return id;
    }

    String getManufacturer() {
        return manufacturer;
    }

    String getModel() {
        return model;
    }

    String getGeneration() {
        return generation;
    }

    String getBodyStyle() {
        return bodyStyle;
    }

    int getRequestCount() {
        return requestCount;
    }

    Instant getLastRequestedAt() {
        return lastRequestedAt;
    }
}
