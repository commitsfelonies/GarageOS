package com.garageos.compliance.internal;

import com.garageos.compliance.EmissionResult;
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
@Table(name = "puc_certificates")
class PucCertificateEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "vehicle_id", nullable = false)
    private UUID vehicleId;

    @Column(name = "certificate_number", nullable = false, length = 100)
    private String certificateNumber;

    @Column(name = "testing_centre_name", length = 150)
    private String testingCentreName;

    @Column(name = "issue_date", nullable = false)
    private LocalDate issueDate;

    @Column(name = "expiry_date", nullable = false)
    private LocalDate expiryDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "emission_result", nullable = false, length = 20)
    private EmissionResult emissionResult = EmissionResult.PASS;

    @Column(name = "test_cost", nullable = false, precision = 10, scale = 2)
    private BigDecimal testCost = BigDecimal.ZERO;

    @Enumerated(EnumType.STRING)
    @Column(name = "verification_status", nullable = false, length = 30)
    private VerificationStatus verificationStatus = VerificationStatus.USER_ENTERED;

    @Column(name = "verification_source", length = 100)
    private String verificationSource;

    @Column(name = "verified_at")
    private Instant verifiedAt;

    @Column(name = "certificate_doc_id")
    private UUID certificateDocId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    protected PucCertificateEntity() {
    }

    PucCertificateEntity(
        UUID vehicleId,
        String certificateNumber,
        String testingCentreName,
        LocalDate issueDate,
        LocalDate expiryDate,
        EmissionResult emissionResult,
        BigDecimal testCost,
        UUID certificateDocId
    ) {
        this.vehicleId = vehicleId;
        this.certificateNumber = certificateNumber.trim();
        this.testingCentreName = testingCentreName != null && !testingCentreName.isBlank()
            ? testingCentreName.trim()
            : null;
        this.issueDate = issueDate;
        this.expiryDate = expiryDate;
        this.emissionResult = emissionResult != null ? emissionResult : EmissionResult.PASS;
        this.testCost = testCost != null ? testCost : BigDecimal.ZERO;
        this.certificateDocId = certificateDocId;
        this.verificationStatus = VerificationStatus.USER_ENTERED;
    }

    void updateManual(
        String certificateNumber,
        String testingCentreName,
        LocalDate issueDate,
        LocalDate expiryDate,
        EmissionResult emissionResult,
        BigDecimal testCost,
        UUID certificateDocId
    ) {
        this.certificateNumber = certificateNumber.trim();
        this.testingCentreName = testingCentreName != null && !testingCentreName.isBlank()
            ? testingCentreName.trim()
            : null;
        this.issueDate = issueDate;
        this.expiryDate = expiryDate;
        this.emissionResult = emissionResult != null ? emissionResult : EmissionResult.PASS;
        this.testCost = testCost != null ? testCost : BigDecimal.ZERO;
        this.certificateDocId = certificateDocId;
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
        String certificateNumber,
        String testingCentreName,
        LocalDate issueDate,
        LocalDate expiryDate,
        EmissionResult emissionResult,
        BigDecimal testCost,
        UUID certificateDocId,
        String verificationSource,
        Instant verifiedAt
    ) {
        this.certificateNumber = certificateNumber.trim();
        this.testingCentreName = testingCentreName != null && !testingCentreName.isBlank()
            ? testingCentreName.trim()
            : null;
        this.issueDate = issueDate;
        this.expiryDate = expiryDate;
        this.emissionResult = emissionResult != null ? emissionResult : EmissionResult.PASS;
        this.testCost = testCost != null ? testCost : BigDecimal.ZERO;
        this.certificateDocId = certificateDocId;
        this.verificationStatus = VerificationStatus.VERIFIED_OFFICIAL;
        this.verificationSource = verificationSource;
        this.verifiedAt = verifiedAt;
    }

    void updateSupplementaryPreservingVerification(BigDecimal testCost, UUID certificateDocId) {
        this.testCost = testCost != null ? testCost : BigDecimal.ZERO;
        this.certificateDocId = certificateDocId;
    }

    UUID getId() {
        return id;
    }

    UUID getVehicleId() {
        return vehicleId;
    }

    String getCertificateNumber() {
        return certificateNumber;
    }

    String getTestingCentreName() {
        return testingCentreName;
    }

    LocalDate getIssueDate() {
        return issueDate;
    }

    LocalDate getExpiryDate() {
        return expiryDate;
    }

    EmissionResult getEmissionResult() {
        return emissionResult;
    }

    BigDecimal getTestCost() {
        return testCost;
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

    UUID getCertificateDocId() {
        return certificateDocId;
    }

    Instant getCreatedAt() {
        return createdAt;
    }
}
