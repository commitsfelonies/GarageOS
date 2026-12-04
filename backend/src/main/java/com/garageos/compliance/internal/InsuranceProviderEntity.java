package com.garageos.compliance.internal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "insurance_providers")
class InsuranceProviderEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, unique = true, length = 60)
    private String code;

    @Column(name = "display_name", nullable = false, length = 150)
    private String displayName;

    @Column(name = "legal_name", nullable = false, length = 200)
    private String legalName;

    @Column(name = "aliases_text", length = 500)
    private String aliasesText;

    @Column(name = "irdai_reg_no", length = 30)
    private String irdaiRegNo;

    @Column(name = "api_lookup_supported", nullable = false)
    private boolean apiLookupSupported;

    @Column(nullable = false)
    private boolean active = true;

    @Column(name = "display_order", nullable = false)
    private int displayOrder = 100;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    protected InsuranceProviderEntity() {
    }

    UUID getId() {
        return id;
    }

    String getCode() {
        return code;
    }

    String getDisplayName() {
        return displayName;
    }

    String getLegalName() {
        return legalName;
    }

    String getAliasesText() {
        return aliasesText;
    }

    String getIrdaiRegNo() {
        return irdaiRegNo;
    }

    boolean isApiLookupSupported() {
        return apiLookupSupported;
    }

    boolean isActive() {
        return active;
    }

    int getDisplayOrder() {
        return displayOrder;
    }
}
