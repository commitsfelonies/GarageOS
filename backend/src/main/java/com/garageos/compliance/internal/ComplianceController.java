package com.garageos.compliance.internal;

import com.garageos.compliance.EmissionResult;
import com.garageos.compliance.PolicyType;
import com.garageos.shared.security.SecurityUtils;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/vehicles/{vehicleId}")
class ComplianceController {

    private final ComplianceService complianceService;

    ComplianceController(ComplianceService complianceService) {
        this.complianceService = complianceService;
    }

    @GetMapping("/insurance-policies")
    @PreAuthorize("@vehicleGuard.canAccess(#vehicleId, 'READ')")
    List<ComplianceService.InsurancePolicyResponse> listInsurancePolicies(@PathVariable UUID vehicleId) {
        return complianceService.listInsurancePolicies(SecurityUtils.requireCurrentUserId(), vehicleId);
    }

    @PostMapping("/insurance-policies")
    @PreAuthorize("@vehicleGuard.canAccess(#vehicleId, 'WRITE')")
    ResponseEntity<ComplianceService.InsurancePolicyResponse> createInsurancePolicy(
        @PathVariable UUID vehicleId,
        @Valid @RequestBody UpsertInsuranceRequest request
    ) {
        ComplianceService.InsurancePolicyResponse created = complianceService.createInsurancePolicy(
            SecurityUtils.requireCurrentUserId(),
            vehicleId,
            toInsuranceCommand(request)
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PatchMapping("/insurance-policies/{policyId}")
    @PreAuthorize("@vehicleGuard.canAccess(#vehicleId, 'WRITE')")
    ComplianceService.InsurancePolicyResponse updateInsurancePolicy(
        @PathVariable UUID vehicleId,
        @PathVariable UUID policyId,
        @Valid @RequestBody UpsertInsuranceRequest request
    ) {
        return complianceService.updateInsurancePolicy(
            SecurityUtils.requireCurrentUserId(),
            vehicleId,
            policyId,
            toInsuranceCommand(request)
        );
    }

    @DeleteMapping("/insurance-policies/{policyId}")
    @PreAuthorize("@vehicleGuard.canAccess(#vehicleId, 'WRITE')")
    ResponseEntity<Void> deleteInsurancePolicy(
        @PathVariable UUID vehicleId,
        @PathVariable UUID policyId
    ) {
        complianceService.deleteInsurancePolicy(SecurityUtils.requireCurrentUserId(), vehicleId, policyId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/puc-certificates")
    @PreAuthorize("@vehicleGuard.canAccess(#vehicleId, 'READ')")
    List<ComplianceService.PucCertificateResponse> listPucCertificates(@PathVariable UUID vehicleId) {
        return complianceService.listPucCertificates(vehicleId);
    }

    @PostMapping("/puc-certificates")
    @PreAuthorize("@vehicleGuard.canAccess(#vehicleId, 'WRITE')")
    ResponseEntity<ComplianceService.PucCertificateResponse> createPucCertificate(
        @PathVariable UUID vehicleId,
        @Valid @RequestBody UpsertPucRequest request
    ) {
        ComplianceService.PucCertificateResponse created = complianceService.createPucCertificate(
            SecurityUtils.requireCurrentUserId(),
            vehicleId,
            toPucCommand(request)
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PatchMapping("/puc-certificates/{pucId}")
    @PreAuthorize("@vehicleGuard.canAccess(#vehicleId, 'WRITE')")
    ComplianceService.PucCertificateResponse updatePucCertificate(
        @PathVariable UUID vehicleId,
        @PathVariable UUID pucId,
        @Valid @RequestBody UpsertPucRequest request
    ) {
        return complianceService.updatePucCertificate(
            SecurityUtils.requireCurrentUserId(),
            vehicleId,
            pucId,
            toPucCommand(request)
        );
    }

    @DeleteMapping("/puc-certificates/{pucId}")
    @PreAuthorize("@vehicleGuard.canAccess(#vehicleId, 'WRITE')")
    ResponseEntity<Void> deletePucCertificate(
        @PathVariable UUID vehicleId,
        @PathVariable UUID pucId
    ) {
        complianceService.deletePucCertificate(SecurityUtils.requireCurrentUserId(), vehicleId, pucId);
        return ResponseEntity.noContent().build();
    }

    private static ComplianceService.InsuranceCommand toInsuranceCommand(UpsertInsuranceRequest req) {
        return new ComplianceService.InsuranceCommand(
            req.insurerName(),
            req.policyNumber(),
            req.policyType(),
            req.startDate(),
            req.expiryDate(),
            req.premiumAmount(),
            req.insuredDeclaredValue(),
            req.policyDocId()
        );
    }

    private static ComplianceService.PucCommand toPucCommand(UpsertPucRequest req) {
        return new ComplianceService.PucCommand(
            req.certificateNumber(),
            req.testingCentreName(),
            req.issueDate(),
            req.expiryDate(),
            req.emissionResult(),
            req.testCost(),
            req.certificateDocId()
        );
    }

    record UpsertInsuranceRequest(
        @NotBlank @Size(max = 150) String insurerName,
        @NotBlank @Size(max = 100) String policyNumber,
        @NotNull PolicyType policyType,
        @NotNull LocalDate startDate,
        @NotNull LocalDate expiryDate,
        @DecimalMin("0.00") BigDecimal premiumAmount,
        @DecimalMin("0.00") BigDecimal insuredDeclaredValue,
        UUID policyDocId
    ) {
    }

    record UpsertPucRequest(
        @NotBlank @Size(max = 100) String certificateNumber,
        @Size(max = 150) String testingCentreName,
        @NotNull LocalDate issueDate,
        @NotNull LocalDate expiryDate,
        EmissionResult emissionResult,
        @DecimalMin("0.00") BigDecimal testCost,
        UUID certificateDocId
    ) {
    }
}
