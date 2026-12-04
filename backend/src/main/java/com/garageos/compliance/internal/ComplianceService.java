package com.garageos.compliance.internal;

import com.garageos.compliance.ComplianceRecordChangedEvent;
import com.garageos.compliance.ComplianceRecordChangedEvent.ChangeAction;
import com.garageos.compliance.ComplianceRecordChangedEvent.ComplianceKind;
import com.garageos.compliance.EmissionResult;
import com.garageos.compliance.PolicyType;
import com.garageos.compliance.VerificationStatus;
import com.garageos.documents.DocumentAccessApi;
import com.garageos.garage.VehicleAccessApi;
import com.garageos.identity.AccessLevel;
import com.garageos.shared.security.PiiMasker;
import com.garageos.shared.web.DomainException;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
class ComplianceService {

    private final InsurancePolicyRepository insuranceRepository;
    private final PucCertificateRepository pucRepository;
    private final VehicleAccessApi vehicleAccessApi;
    private final DocumentAccessApi documentAccessApi;
    private final ApplicationEventPublisher eventPublisher;

    ComplianceService(
        InsurancePolicyRepository insuranceRepository,
        PucCertificateRepository pucRepository,
        VehicleAccessApi vehicleAccessApi,
        DocumentAccessApi documentAccessApi,
        ApplicationEventPublisher eventPublisher
    ) {
        this.insuranceRepository = insuranceRepository;
        this.pucRepository = pucRepository;
        this.vehicleAccessApi = vehicleAccessApi;
        this.documentAccessApi = documentAccessApi;
        this.eventPublisher = eventPublisher;
    }

    List<InsurancePolicyResponse> listInsurancePolicies(UUID vehicleId) {
        return listInsurancePolicies(null, vehicleId);
    }

    List<InsurancePolicyResponse> listInsurancePolicies(UUID actorUserId, UUID vehicleId) {
        boolean maskPii = actorUserId != null
            && !vehicleAccessApi.hasVehicleAccess(actorUserId, vehicleId, AccessLevel.ADMIN);
        return insuranceRepository.findAllByVehicleIdOrderByExpiryDateDescCreatedAtDesc(vehicleId)
            .stream()
            .map(e -> InsurancePolicyResponse.from(e, maskPii))
            .toList();
    }

    @Transactional
    InsurancePolicyResponse createInsurancePolicy(UUID actorUserId, UUID vehicleId, InsuranceCommand cmd) {
        UUID accountId = vehicleAccessApi.findAccountIdForVehicle(vehicleId)
            .orElseThrow(() -> DomainException.notFound("Vehicle not found"));

        validateDates(cmd.startDate(), cmd.expiryDate(), "Policy expiry date must be on or after start date");
        validateDoc(vehicleId, cmd.policyDocId());

        InsurancePolicyEntity entity = new InsurancePolicyEntity(
            vehicleId,
            cmd.insurerName(),
            cmd.policyNumber(),
            cmd.policyType(),
            cmd.startDate(),
            cmd.expiryDate(),
            normalizeAmount(cmd.premiumAmount()),
            cmd.insuredDeclaredValue(),
            cmd.policyDocId()
        );

        InsurancePolicyEntity saved = insuranceRepository.save(entity);

        eventPublisher.publishEvent(new ComplianceRecordChangedEvent(
            ChangeAction.CREATED,
            ComplianceKind.INSURANCE,
            saved.getId(),
            accountId,
            vehicleId,
            "Insurance · " + saved.getInsurerName() + " (" + saved.getPolicyNumber() + ")",
            saved.getPremiumAmount(),
            saved.getStartDate(),
            saved.getExpiryDate(),
            saved.getPolicyDocId(),
            actorUserId
        ));

        return InsurancePolicyResponse.from(saved);
    }

    @Transactional
    InsurancePolicyResponse updateInsurancePolicy(
        UUID actorUserId,
        UUID vehicleId,
        UUID policyId,
        InsuranceCommand cmd
    ) {
        UUID accountId = vehicleAccessApi.findAccountIdForVehicle(vehicleId)
            .orElseThrow(() -> DomainException.notFound("Vehicle not found"));

        InsurancePolicyEntity existing = insuranceRepository.findByIdAndVehicleId(policyId, vehicleId)
            .orElseThrow(() -> DomainException.notFound("Insurance policy not found"));

        validateDates(cmd.startDate(), cmd.expiryDate(), "Policy expiry date must be on or after start date");
        validateDoc(vehicleId, cmd.policyDocId());

        existing.updateManual(
            cmd.insurerName(),
            cmd.policyNumber(),
            cmd.policyType(),
            cmd.startDate(),
            cmd.expiryDate(),
            normalizeAmount(cmd.premiumAmount()),
            cmd.insuredDeclaredValue(),
            cmd.policyDocId()
        );

        InsurancePolicyEntity saved = insuranceRepository.save(existing);

        eventPublisher.publishEvent(new ComplianceRecordChangedEvent(
            ChangeAction.UPDATED,
            ComplianceKind.INSURANCE,
            saved.getId(),
            accountId,
            vehicleId,
            "Insurance · " + saved.getInsurerName() + " (" + saved.getPolicyNumber() + ")",
            saved.getPremiumAmount(),
            saved.getStartDate(),
            saved.getExpiryDate(),
            saved.getPolicyDocId(),
            actorUserId
        ));

        return InsurancePolicyResponse.from(saved);
    }

    @Transactional
    void deleteInsurancePolicy(UUID actorUserId, UUID vehicleId, UUID policyId) {
        UUID accountId = vehicleAccessApi.findAccountIdForVehicle(vehicleId)
            .orElseThrow(() -> DomainException.notFound("Vehicle not found"));

        InsurancePolicyEntity existing = insuranceRepository.findByIdAndVehicleId(policyId, vehicleId)
            .orElseThrow(() -> DomainException.notFound("Insurance policy not found"));

        insuranceRepository.delete(existing);

        eventPublisher.publishEvent(new ComplianceRecordChangedEvent(
            ChangeAction.DELETED,
            ComplianceKind.INSURANCE,
            policyId,
            accountId,
            vehicleId,
            "Insurance · " + existing.getInsurerName(),
            existing.getPremiumAmount(),
            existing.getStartDate(),
            existing.getExpiryDate(),
            existing.getPolicyDocId(),
            actorUserId
        ));
    }

    List<PucCertificateResponse> listPucCertificates(UUID vehicleId) {
        return pucRepository.findAllByVehicleIdOrderByExpiryDateDescCreatedAtDesc(vehicleId)
            .stream()
            .map(PucCertificateResponse::from)
            .toList();
    }

    @Transactional
    PucCertificateResponse createPucCertificate(UUID actorUserId, UUID vehicleId, PucCommand cmd) {
        UUID accountId = vehicleAccessApi.findAccountIdForVehicle(vehicleId)
            .orElseThrow(() -> DomainException.notFound("Vehicle not found"));

        validateDates(cmd.issueDate(), cmd.expiryDate(), "PUC expiry date must be on or after issue date");
        validateDoc(vehicleId, cmd.certificateDocId());

        PucCertificateEntity entity = new PucCertificateEntity(
            vehicleId,
            cmd.certificateNumber(),
            cmd.testingCentreName(),
            cmd.issueDate(),
            cmd.expiryDate(),
            cmd.emissionResult(),
            normalizeAmount(cmd.testCost()),
            cmd.certificateDocId()
        );

        PucCertificateEntity saved = pucRepository.save(entity);

        eventPublisher.publishEvent(new ComplianceRecordChangedEvent(
            ChangeAction.CREATED,
            ComplianceKind.PUC,
            saved.getId(),
            accountId,
            vehicleId,
            "PUC · " + saved.getCertificateNumber(),
            saved.getTestCost(),
            saved.getIssueDate(),
            saved.getExpiryDate(),
            saved.getCertificateDocId(),
            actorUserId
        ));

        return PucCertificateResponse.from(saved);
    }

    @Transactional
    PucCertificateResponse updatePucCertificate(
        UUID actorUserId,
        UUID vehicleId,
        UUID pucId,
        PucCommand cmd
    ) {
        UUID accountId = vehicleAccessApi.findAccountIdForVehicle(vehicleId)
            .orElseThrow(() -> DomainException.notFound("Vehicle not found"));

        PucCertificateEntity existing = pucRepository.findByIdAndVehicleId(pucId, vehicleId)
            .orElseThrow(() -> DomainException.notFound("PUC certificate not found"));

        validateDates(cmd.issueDate(), cmd.expiryDate(), "PUC expiry date must be on or after issue date");
        validateDoc(vehicleId, cmd.certificateDocId());

        existing.updateManual(
            cmd.certificateNumber(),
            cmd.testingCentreName(),
            cmd.issueDate(),
            cmd.expiryDate(),
            cmd.emissionResult(),
            normalizeAmount(cmd.testCost()),
            cmd.certificateDocId()
        );

        PucCertificateEntity saved = pucRepository.save(existing);

        eventPublisher.publishEvent(new ComplianceRecordChangedEvent(
            ChangeAction.UPDATED,
            ComplianceKind.PUC,
            saved.getId(),
            accountId,
            vehicleId,
            "PUC · " + saved.getCertificateNumber(),
            saved.getTestCost(),
            saved.getIssueDate(),
            saved.getExpiryDate(),
            saved.getCertificateDocId(),
            actorUserId
        ));

        return PucCertificateResponse.from(saved);
    }

    @Transactional
    void deletePucCertificate(UUID actorUserId, UUID vehicleId, UUID pucId) {
        UUID accountId = vehicleAccessApi.findAccountIdForVehicle(vehicleId)
            .orElseThrow(() -> DomainException.notFound("Vehicle not found"));

        PucCertificateEntity existing = pucRepository.findByIdAndVehicleId(pucId, vehicleId)
            .orElseThrow(() -> DomainException.notFound("PUC certificate not found"));

        pucRepository.delete(existing);

        eventPublisher.publishEvent(new ComplianceRecordChangedEvent(
            ChangeAction.DELETED,
            ComplianceKind.PUC,
            pucId,
            accountId,
            vehicleId,
            "PUC · " + existing.getCertificateNumber(),
            existing.getTestCost(),
            existing.getIssueDate(),
            existing.getExpiryDate(),
            existing.getCertificateDocId(),
            actorUserId
        ));
    }

    private void validateDoc(UUID vehicleId, UUID docId) {
        if (docId != null && !documentAccessApi.isActiveDocumentForVehicle(vehicleId, docId)) {
            throw DomainException.badRequest("Attached document was not found or is not active for this vehicle");
        }
    }

    private static void validateDates(LocalDate start, LocalDate end, String message) {
        if (end.isBefore(start)) {
            throw DomainException.badRequest(message);
        }
    }

    private static BigDecimal normalizeAmount(BigDecimal value) {
        return value != null
            ? value.setScale(2, RoundingMode.HALF_UP)
            : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    }

    record InsuranceCommand(
        String insurerName,
        String policyNumber,
        PolicyType policyType,
        LocalDate startDate,
        LocalDate expiryDate,
        BigDecimal premiumAmount,
        BigDecimal insuredDeclaredValue,
        UUID policyDocId
    ) {
    }

    record InsurancePolicyResponse(
        UUID id,
        UUID vehicleId,
        String insurerName,
        String policyNumber,
        PolicyType policyType,
        LocalDate startDate,
        LocalDate expiryDate,
        BigDecimal premiumAmount,
        BigDecimal insuredDeclaredValue,
        VerificationStatus verificationStatus,
        String verificationSource,
        Instant verifiedAt,
        UUID policyDocId,
        Instant createdAt
    ) {
        static InsurancePolicyResponse from(InsurancePolicyEntity e) {
            return from(e, false);
        }

        static InsurancePolicyResponse from(InsurancePolicyEntity e, boolean maskSensitivePii) {
            String exposedPolicyNumber = maskSensitivePii
                ? PiiMasker.maskSensitiveCode(e.getPolicyNumber())
                : e.getPolicyNumber();
            return new InsurancePolicyResponse(
                e.getId(),
                e.getVehicleId(),
                e.getInsurerName(),
                exposedPolicyNumber,
                e.getPolicyType(),
                e.getStartDate(),
                e.getExpiryDate(),
                e.getPremiumAmount(),
                e.getInsuredDeclaredValue(),
                e.getVerificationStatus(),
                e.getVerificationSource(),
                e.getVerifiedAt(),
                e.getPolicyDocId(),
                e.getCreatedAt()
            );
        }
    }

    record PucCommand(
        String certificateNumber,
        String testingCentreName,
        LocalDate issueDate,
        LocalDate expiryDate,
        EmissionResult emissionResult,
        BigDecimal testCost,
        UUID certificateDocId
    ) {
    }

    record PucCertificateResponse(
        UUID id,
        UUID vehicleId,
        String certificateNumber,
        String testingCentreName,
        LocalDate issueDate,
        LocalDate expiryDate,
        EmissionResult emissionResult,
        BigDecimal testCost,
        VerificationStatus verificationStatus,
        String verificationSource,
        Instant verifiedAt,
        UUID certificateDocId,
        Instant createdAt
    ) {
        static PucCertificateResponse from(PucCertificateEntity e) {
            return new PucCertificateResponse(
                e.getId(),
                e.getVehicleId(),
                e.getCertificateNumber(),
                e.getTestingCentreName(),
                e.getIssueDate(),
                e.getExpiryDate(),
                e.getEmissionResult(),
                e.getTestCost(),
                e.getVerificationStatus(),
                e.getVerificationSource(),
                e.getVerifiedAt(),
                e.getCertificateDocId(),
                e.getCreatedAt()
            );
        }
    }
}
