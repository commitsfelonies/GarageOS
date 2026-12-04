package com.garageos.compliance;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public interface ComplianceReadApi {

    Map<UUID, VehicleComplianceSummary> findLatestComplianceByVehicleIds(Collection<UUID> vehicleIds);

    ComplianceExportBundle listComplianceForExport(UUID vehicleId);

    record InsuranceExportRecord(
        UUID id,
        UUID vehicleId,
        String insurerName,
        String policyNumber,
        PolicyType policyType,
        LocalDate startDate,
        LocalDate expiryDate,
        BigDecimal premiumAmount,
        VerificationStatus verificationStatus,
        String verificationSource,
        Instant verifiedAt
    ) {
    }

    record PucExportRecord(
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
        Instant verifiedAt
    ) {
    }

    record ComplianceExportBundle(
        List<InsuranceExportRecord> insurancePolicies,
        List<PucExportRecord> pucCertificates
    ) {
    }

    record VehicleComplianceSummary(
        UUID vehicleId,
        UUID latestInsuranceId,
        String insurerName,
        LocalDate insuranceExpiryDate,
        VerificationStatus insuranceVerificationStatus,
        String insuranceVerificationSource,
        Instant insuranceVerifiedAt,
        UUID latestPucId,
        LocalDate pucExpiryDate,
        EmissionResult pucEmissionResult,
        VerificationStatus pucVerificationStatus,
        String pucVerificationSource,
        Instant pucVerifiedAt
    ) {
    }
}
