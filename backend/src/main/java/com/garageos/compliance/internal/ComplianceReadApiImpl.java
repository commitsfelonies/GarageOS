package com.garageos.compliance.internal;

import com.garageos.compliance.ComplianceReadApi;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
class ComplianceReadApiImpl implements ComplianceReadApi {

    private final InsurancePolicyRepository insuranceRepository;
    private final PucCertificateRepository pucRepository;

    ComplianceReadApiImpl(
        InsurancePolicyRepository insuranceRepository,
        PucCertificateRepository pucRepository
    ) {
        this.insuranceRepository = insuranceRepository;
        this.pucRepository = pucRepository;
    }

    @Override
    public Map<UUID, VehicleComplianceSummary> findLatestComplianceByVehicleIds(Collection<UUID> vehicleIds) {
        if (vehicleIds == null || vehicleIds.isEmpty()) {
            return Collections.emptyMap();
        }

        Map<UUID, VehicleComplianceSummary> result = new LinkedHashMap<>();
        for (UUID vehicleId : vehicleIds) {
            InsurancePolicyEntity latestPolicy = insuranceRepository
                .findAllByVehicleIdOrderByExpiryDateDescCreatedAtDesc(vehicleId)
                .stream()
                .findFirst()
                .orElse(null);

            PucCertificateEntity latestPuc = pucRepository
                .findAllByVehicleIdOrderByExpiryDateDescCreatedAtDesc(vehicleId)
                .stream()
                .findFirst()
                .orElse(null);

            result.put(vehicleId, new VehicleComplianceSummary(
                vehicleId,
                latestPolicy != null ? latestPolicy.getId() : null,
                latestPolicy != null ? latestPolicy.getInsurerName() : null,
                latestPolicy != null ? latestPolicy.getExpiryDate() : null,
                latestPolicy != null ? latestPolicy.getVerificationStatus() : null,
                latestPolicy != null ? latestPolicy.getVerificationSource() : null,
                latestPolicy != null ? latestPolicy.getVerifiedAt() : null,
                latestPuc != null ? latestPuc.getId() : null,
                latestPuc != null ? latestPuc.getExpiryDate() : null,
                latestPuc != null ? latestPuc.getEmissionResult() : null,
                latestPuc != null ? latestPuc.getVerificationStatus() : null,
                latestPuc != null ? latestPuc.getVerificationSource() : null,
                latestPuc != null ? latestPuc.getVerifiedAt() : null
            ));
        }
        return result;
    }

    @Override
    public ComplianceExportBundle listComplianceForExport(UUID vehicleId) {
        var policies = insuranceRepository.findAllByVehicleIdOrderByExpiryDateDescCreatedAtDesc(vehicleId)
            .stream()
            .map(p -> new InsuranceExportRecord(
                p.getId(),
                p.getVehicleId(),
                p.getInsurerName(),
                p.getPolicyNumber(),
                p.getPolicyType(),
                p.getStartDate(),
                p.getExpiryDate(),
                p.getPremiumAmount(),
                p.getVerificationStatus(),
                p.getVerificationSource(),
                p.getVerifiedAt()
            ))
            .toList();

        var pucs = pucRepository.findAllByVehicleIdOrderByExpiryDateDescCreatedAtDesc(vehicleId)
            .stream()
            .map(c -> new PucExportRecord(
                c.getId(),
                c.getVehicleId(),
                c.getCertificateNumber(),
                c.getTestingCentreName(),
                c.getIssueDate(),
                c.getExpiryDate(),
                c.getEmissionResult(),
                c.getTestCost(),
                c.getVerificationStatus(),
                c.getVerificationSource(),
                c.getVerifiedAt()
            ))
            .toList();

        return new ComplianceExportBundle(policies, pucs);
    }
}
