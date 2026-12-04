package com.garageos.compliance.internal;

import com.garageos.compliance.PolicyType;
import com.garageos.compliance.VerificationStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "insurance_policies")
class InsurancePolicyEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "vehicle_id", nullable = false)
    private UUID vehicleId;

    @Column(name = "insurer_name", nullable = false, length = 150)
    private String insurerName;

    @Column(name = "policy_number", nullable = false, length = 100)
    private String policyNumber;

    @Enumerated(EnumType.STRING)
    @Column(name = "policy_type", nullable = false, length = 30)
    private PolicyType policyType;

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Column(name = "expiry_date", nullable = false)
    private LocalDate expiryDate;

    @Column(name = "premium_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal premiumAmount = BigDecimal.ZERO;

    @Column(name = "insured_declared_value", precision = 14, scale = 2)
    private BigDecimal insuredDeclaredValue;

    @Enumerated(EnumType.STRING)
    @Column(name = "verification_status", nullable = false, length = 30)
    private VerificationStatus verificationStatus = VerificationStatus.USER_ENTERED;

    @Column(name = "verification_source", length = 100)
    private String verificationSource;

    @Column(name = "verified_at")
    private Instant verifiedAt;

    @Column(name = "policy_doc_id")
    private UUID policyDocId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    protected InsurancePolicyEntity() {
    }

    InsurancePolicyEntity(
        UUID vehicleId,
        String insurerName,
        String policyNumber,
        PolicyType policyType,
        LocalDate startDate,
        LocalDate expiryDate,
        BigDecimal premiumAmount,
        BigDecimal insuredDeclaredValue,
        UUID policyDocId
    ) {
        this.vehicleId = vehicleId;
        this.insurerName = insurerName.trim();
        this.policyNumber = policyNumber.trim();
        this.policyType = policyType;
        this.startDate = startDate;
        this.expiryDate = expiryDate;
        this.premiumAmount = premiumAmount != null ? premiumAmount : BigDecimal.ZERO;
        this.insuredDeclaredValue = insuredDeclaredValue;
        this.policyDocId = policyDocId;
        this.verificationStatus = VerificationStatus.USER_ENTERED;
    }

    void updateManual(
        String insurerName,
        String policyNumber,
        PolicyType policyType,
        LocalDate startDate,
        LocalDate expiryDate,
        BigDecimal premiumAmount,
        BigDecimal insuredDeclaredValue,
        UUID policyDocId
    ) {
        this.insurerName = insurerName.trim();
        this.policyNumber = policyNumber.trim();
        this.policyType = policyType;
        this.startDate = startDate;
        this.expiryDate = expiryDate;
        this.premiumAmount = premiumAmount != null ? premiumAmount : BigDecimal.ZERO;
        this.insuredDeclaredValue = insuredDeclaredValue;
        this.policyDocId = policyDocId;
        // Manual edits invalidate any prior official verification stamp.
        this.verificationStatus = VerificationStatus.USER_ENTERED;
        this.verificationSource = null;
        this.verifiedAt = null;
    }

    void markOfficiallyVerified(String verificationSource, Instant verifiedAt) {
        this.verificationStatus = VerificationStatus.VERIFIED_OFFICIAL;
        this.verificationSource = verificationSource;
        this.verifiedAt = verifiedAt;
    }

    void applyVerifiedDetails(
        String insurerName,
        String policyNumber,
        PolicyType policyType,
        LocalDate startDate,
        LocalDate expiryDate,
        BigDecimal premiumAmount,
        BigDecimal insuredDeclaredValue,
        UUID policyDocId,
        String verificationSource,
        Instant verifiedAt
    ) {
        this.insurerName = insurerName.trim();
        this.policyNumber = policyNumber.trim();
        this.policyType = policyType;
        this.startDate = startDate;
        this.expiryDate = expiryDate;
        this.premiumAmount = premiumAmount != null ? premiumAmount : BigDecimal.ZERO;
        this.insuredDeclaredValue = insuredDeclaredValue;
        this.policyDocId = policyDocId;
        this.verificationStatus = VerificationStatus.VERIFIED_OFFICIAL;
        this.verificationSource = verificationSource;
        this.verifiedAt = verifiedAt;
    }

    void updateSupplementaryPreservingVerification(BigDecimal premiumAmount, UUID policyDocId) {
        this.premiumAmount = premiumAmount != null ? premiumAmount : BigDecimal.ZERO;
        this.policyDocId = policyDocId;
    }

    UUID getId() {
        return id;
    }

    UUID getVehicleId() {
        return vehicleId;
    }

    String getInsurerName() {
        return insurerName;
    }

    String getPolicyNumber() {
        return policyNumber;
    }

    PolicyType getPolicyType() {
        return policyType;
    }

    LocalDate getStartDate() {
        return startDate;
    }

    LocalDate getExpiryDate() {
        return expiryDate;
    }

    BigDecimal getPremiumAmount() {
        return premiumAmount;
    }

    BigDecimal getInsuredDeclaredValue() {
        return insuredDeclaredValue;
    }

    VerificationStatus getVerificationStatus() {
        return verificationStatus;
    }

    String getVerificationSource() {
        return verificationSource;
    }

    Instant getVerifiedAt() {
        return verifiedAt;
    }

    UUID getPolicyDocId() {
        return policyDocId;
    }

    Instant getCreatedAt() {
        return createdAt;
    }
}
