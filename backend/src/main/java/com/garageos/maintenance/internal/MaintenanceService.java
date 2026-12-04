package com.garageos.maintenance.internal;

import com.garageos.documents.DocumentAccessApi;
import com.garageos.garage.VehicleAccessApi;
import com.garageos.maintenance.ComponentConditionStatus;
import com.garageos.maintenance.ComponentType;
import com.garageos.maintenance.MaintenanceCategory;
import com.garageos.maintenance.MaintenanceReadApi;
import com.garageos.maintenance.MaintenanceRecordChangedEvent;
import com.garageos.maintenance.MaintenanceRecordChangedEvent.ChangeAction;
import com.garageos.shared.audit.AuditService;
import com.garageos.shared.web.DomainException;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
class MaintenanceService implements MaintenanceReadApi {

    private final MaintenanceRecordRepository maintenanceRepository;
    private final ComponentHealthRepository componentHealthRepository;
    private final ComponentInspectionRepository inspectionRepository;
    private final VehicleAccessApi vehicleAccessApi;
    private final DocumentAccessApi documentAccessApi;
    private final ApplicationEventPublisher eventPublisher;
    private final AuditService auditService;

    MaintenanceService(
        MaintenanceRecordRepository maintenanceRepository,
        ComponentHealthRepository componentHealthRepository,
        ComponentInspectionRepository inspectionRepository,
        VehicleAccessApi vehicleAccessApi,
        DocumentAccessApi documentAccessApi,
        ApplicationEventPublisher eventPublisher,
        AuditService auditService
    ) {
        this.maintenanceRepository = maintenanceRepository;
        this.componentHealthRepository = componentHealthRepository;
        this.inspectionRepository = inspectionRepository;
        this.vehicleAccessApi = vehicleAccessApi;
        this.documentAccessApi = documentAccessApi;
        this.eventPublisher = eventPublisher;
        this.auditService = auditService;
    }

    @Override
    public VehicleMaintenanceSnapshot getVehicleMaintenanceSnapshot(UUID vehicleId) {
        List<MaintenanceRecordEntity> records = maintenanceRepository.findAllByVehicleIdOrderByServiceDateDescCreatedAtDesc(vehicleId);
        BigDecimal totalSpend = records.stream()
            .map(MaintenanceRecordEntity::getTotalCost)
            .reduce(BigDecimal.ZERO, BigDecimal::add)
            .setScale(2, RoundingMode.HALF_UP);
        LocalDate lastServiceDate = records.isEmpty() ? null : records.getFirst().getServiceDate();

        List<ComponentSummary> components = componentHealthRepository.findAllByVehicleIdOrderByUpdatedAtDesc(vehicleId)
            .stream()
            .map(c -> new ComponentSummary(
                c.getId(),
                c.getComponentType(),
                c.getBrandModel(),
                c.getInstalledDate(),
                c.getInstalledOdometer(),
                c.getConditionStatus(),
                c.getWarrantyExpiryDate(),
                c.getExpectedIntervalKm(),
                c.getExpectedIntervalMonths(),
                c.getLastInspectedDate()
            ))
            .toList();

        return new VehicleMaintenanceSnapshot(
            vehicleId,
            records.size(),
            lastServiceDate,
            totalSpend,
            components
        );
    }

    @Override
    public List<MaintenanceExportRecord> listMaintenanceForExport(UUID vehicleId) {
        return maintenanceRepository.findAllByVehicleIdOrderByServiceDateDescCreatedAtDesc(vehicleId)
            .stream()
            .map(e -> new MaintenanceExportRecord(
                e.getId(),
                e.getVehicleId(),
                e.getCategory(),
                e.getTitle(),
                e.getDescription(),
                e.getServiceDate(),
                e.getOdometerAtService(),
                e.getProviderName(),
                e.getTotalCost(),
                e.getNextDueDate(),
                e.getNextDueOdometer()
            ))
            .toList();
    }

    List<MaintenanceRecordResponse> listMaintenanceRecords(UUID vehicleId) {
        return maintenanceRepository.findAllByVehicleIdOrderByServiceDateDescCreatedAtDesc(vehicleId)
            .stream()
            .map(MaintenanceRecordResponse::from)
            .toList();
    }

    @Transactional
    MaintenanceRecordResponse createMaintenanceRecord(
        UUID actorUserId,
        UUID vehicleId,
        MaintenanceCommand cmd
    ) {
        UUID accountId = vehicleAccessApi.findAccountIdForVehicle(vehicleId)
            .orElseThrow(() -> DomainException.notFound("Vehicle not found"));

        validateInvoiceDoc(vehicleId, cmd.invoiceDocId());
        BigDecimal cost = normalizeCost(cmd.totalCost());

        MaintenanceRecordEntity saved = maintenanceRepository.save(new MaintenanceRecordEntity(
            vehicleId,
            cmd.category(),
            cmd.title(),
            cmd.description(),
            cmd.serviceDate(),
            cmd.odometerAtService(),
            cmd.providerName(),
            cmd.providerLocation(),
            cost,
            cmd.invoiceDocId(),
            cmd.nextDueDate(),
            cmd.nextDueOdometer(),
            actorUserId
        ));

        if (saved.getOdometerAtService() != null) {
            vehicleAccessApi.syncOdometerFromSource(
                vehicleId,
                saved.getOdometerAtService(),
                "MAINTENANCE",
                saved.getId(),
                actorUserId,
                saved.getServiceDate().atStartOfDay().toInstant(ZoneOffset.UTC)
            );
        }

        eventPublisher.publishEvent(new MaintenanceRecordChangedEvent(
            ChangeAction.CREATED,
            saved.getId(),
            accountId,
            vehicleId,
            saved.getCategory(),
            saved.getTitle(),
            saved.getTotalCost(),
            saved.getServiceDate(),
            saved.getInvoiceDocId(),
            actorUserId
        ));

        recordAudit(
            accountId,
            actorUserId,
            "MAINTENANCE_RECORD",
            saved.getId(),
            "MAINTENANCE_LOGGED",
            "{\"category\":\"" + saved.getCategory().name() + "\"}"
        );

        return MaintenanceRecordResponse.from(saved);
    }

    @Transactional
    MaintenanceRecordResponse updateMaintenanceRecord(
        UUID actorUserId,
        UUID vehicleId,
        UUID recordId,
        MaintenanceCommand cmd
    ) {
        UUID accountId = vehicleAccessApi.findAccountIdForVehicle(vehicleId)
            .orElseThrow(() -> DomainException.notFound("Vehicle not found"));

        MaintenanceRecordEntity existing = maintenanceRepository.findByIdAndVehicleId(recordId, vehicleId)
            .orElseThrow(() -> DomainException.notFound("Maintenance record not found"));

        validateInvoiceDoc(vehicleId, cmd.invoiceDocId());
        BigDecimal cost = normalizeCost(cmd.totalCost());

        existing.update(
            cmd.category(),
            cmd.title(),
            cmd.description(),
            cmd.serviceDate(),
            cmd.odometerAtService(),
            cmd.providerName(),
            cmd.providerLocation(),
            cost,
            cmd.invoiceDocId(),
            cmd.nextDueDate(),
            cmd.nextDueOdometer()
        );
        MaintenanceRecordEntity saved = maintenanceRepository.save(existing);

        if (saved.getOdometerAtService() != null) {
            vehicleAccessApi.syncOdometerFromSource(
                vehicleId,
                saved.getOdometerAtService(),
                "MAINTENANCE",
                saved.getId(),
                actorUserId,
                saved.getServiceDate().atStartOfDay().toInstant(ZoneOffset.UTC)
            );
        }

        eventPublisher.publishEvent(new MaintenanceRecordChangedEvent(
            ChangeAction.UPDATED,
            saved.getId(),
            accountId,
            vehicleId,
            saved.getCategory(),
            saved.getTitle(),
            saved.getTotalCost(),
            saved.getServiceDate(),
            saved.getInvoiceDocId(),
            actorUserId
        ));

        return MaintenanceRecordResponse.from(saved);
    }

    @Transactional
    void deleteMaintenanceRecord(UUID actorUserId, UUID vehicleId, UUID recordId) {
        UUID accountId = vehicleAccessApi.findAccountIdForVehicle(vehicleId)
            .orElseThrow(() -> DomainException.notFound("Vehicle not found"));

        MaintenanceRecordEntity existing = maintenanceRepository.findByIdAndVehicleId(recordId, vehicleId)
            .orElseThrow(() -> DomainException.notFound("Maintenance record not found"));

        maintenanceRepository.delete(existing);

        eventPublisher.publishEvent(new MaintenanceRecordChangedEvent(
            ChangeAction.DELETED,
            recordId,
            accountId,
            vehicleId,
            existing.getCategory(),
            existing.getTitle(),
            existing.getTotalCost(),
            existing.getServiceDate(),
            existing.getInvoiceDocId(),
            actorUserId
        ));

        recordAudit(accountId, actorUserId, "MAINTENANCE_RECORD", recordId, "MAINTENANCE_DELETED", null);
    }

    List<ComponentHealthResponse> listComponentHealth(UUID vehicleId) {
        return componentHealthRepository.findAllByVehicleIdOrderByUpdatedAtDesc(vehicleId)
            .stream()
            .map(ComponentHealthResponse::from)
            .toList();
    }

    @Transactional
    ComponentHealthResponse createComponentHealth(UUID actorUserId, UUID vehicleId, ComponentHealthCommand cmd) {
        UUID accountId = vehicleAccessApi.findAccountIdForVehicle(vehicleId)
            .orElseThrow(() -> DomainException.notFound("Vehicle not found"));

        ComponentHealthEntity saved = componentHealthRepository.save(new ComponentHealthEntity(
            vehicleId,
            cmd.componentType(),
            cmd.brandModel(),
            cmd.installedDate(),
            cmd.installedOdometer(),
            cmd.conditionStatus(),
            cmd.warrantyExpiryDate(),
            cmd.notes(),
            cmd.expectedIntervalKm(),
            cmd.expectedIntervalMonths(),
            cmd.replacementCost() != null ? cmd.replacementCost().setScale(2, RoundingMode.HALF_UP) : null,
            cmd.lastInspectedDate()
        ));

        if (inspectionRepository != null) {
            LocalDate initialDate = cmd.lastInspectedDate() != null
                ? cmd.lastInspectedDate()
                : (cmd.installedDate() != null ? cmd.installedDate() : LocalDate.now());
            inspectionRepository.save(new ComponentInspectionEntity(
                saved.getId(),
                vehicleId,
                initialDate,
                cmd.installedOdometer(),
                saved.getConditionStatus(),
                cmd.notes() != null && !cmd.notes().isBlank() ? cmd.notes() : "Baseline component record",
                BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP),
                actorUserId
            ));
        }
        recordAudit(
            accountId,
            actorUserId,
            "COMPONENT_HEALTH",
            saved.getId(),
            "COMPONENT_CREATED",
            "{\"componentType\":\"" + saved.getComponentType().name() + "\"}"
        );
        return ComponentHealthResponse.from(saved);
    }

    @Transactional
    ComponentHealthResponse updateComponentHealth(
        UUID actorUserId,
        UUID vehicleId,
        UUID componentId,
        ComponentHealthCommand cmd
    ) {
        UUID accountId = vehicleAccessApi.findAccountIdForVehicle(vehicleId)
            .orElseThrow(() -> DomainException.notFound("Vehicle not found"));

        ComponentHealthEntity existing = componentHealthRepository.findByIdAndVehicleId(componentId, vehicleId)
            .orElseThrow(() -> DomainException.notFound("Component health record not found"));

        existing.update(
            cmd.componentType(),
            cmd.brandModel(),
            cmd.installedDate(),
            cmd.installedOdometer(),
            cmd.conditionStatus(),
            cmd.warrantyExpiryDate(),
            cmd.notes(),
            cmd.expectedIntervalKm(),
            cmd.expectedIntervalMonths(),
            cmd.replacementCost() != null ? cmd.replacementCost().setScale(2, RoundingMode.HALF_UP) : null,
            cmd.lastInspectedDate()
        );
        ComponentHealthEntity saved = componentHealthRepository.save(existing);
        recordAudit(
            accountId,
            actorUserId,
            "COMPONENT_HEALTH",
            saved.getId(),
            "COMPONENT_UPDATED",
            "{\"conditionStatus\":\"" + saved.getConditionStatus().name() + "\"}"
        );
        return ComponentHealthResponse.from(saved);
    }

    @Transactional
    void deleteComponentHealth(UUID vehicleId, UUID componentId) {
        ComponentHealthEntity existing = componentHealthRepository.findByIdAndVehicleId(componentId, vehicleId)
            .orElseThrow(() -> DomainException.notFound("Component health record not found"));
        componentHealthRepository.delete(existing);
    }

    List<ComponentInspectionResponse> listComponentInspections(UUID vehicleId, UUID componentId) {
        componentHealthRepository.findByIdAndVehicleId(componentId, vehicleId)
            .orElseThrow(() -> DomainException.notFound("Component health record not found"));
        return inspectionRepository
            .findAllByComponentIdAndVehicleIdOrderByInspectedDateDescCreatedAtDesc(componentId, vehicleId)
            .stream()
            .map(ComponentInspectionResponse::from)
            .toList();
    }

    @Transactional
    ComponentInspectionResponse recordComponentInspection(
        UUID actorUserId,
        UUID vehicleId,
        UUID componentId,
        ComponentInspectionCommand cmd
    ) {
        UUID accountId = vehicleAccessApi.findAccountIdForVehicle(vehicleId)
            .orElseThrow(() -> DomainException.notFound("Vehicle not found"));
        ComponentHealthEntity component = componentHealthRepository.findByIdAndVehicleId(componentId, vehicleId)
            .orElseThrow(() -> DomainException.notFound("Component health record not found"));

        LocalDate inspectedDate = cmd.inspectedDate() != null ? cmd.inspectedDate() : LocalDate.now();
        ComponentConditionStatus status = cmd.conditionStatus() != null
            ? cmd.conditionStatus()
            : component.getConditionStatus();

        ComponentInspectionEntity saved = inspectionRepository.save(new ComponentInspectionEntity(
            componentId,
            vehicleId,
            inspectedDate,
            cmd.odometerAtInspection(),
            status,
            cmd.notes(),
            normalizeCost(cmd.inspectionCost()),
            actorUserId
        ));

        component.applyInspection(inspectedDate, status);
        componentHealthRepository.save(component);

        recordAudit(
            accountId,
            actorUserId,
            "COMPONENT_INSPECTION",
            saved.getId(),
            "COMPONENT_INSPECTED",
            "{\"conditionStatus\":\"" + status.name() + "\"}"
        );

        return ComponentInspectionResponse.from(saved);
    }

    private void recordAudit(
        UUID accountId,
        UUID actorUserId,
        String entityType,
        UUID entityId,
        String action,
        String metadataJson
    ) {
        if (auditService != null) {
            auditService.record(accountId, actorUserId, entityType, entityId, action, metadataJson);
        }
    }

    private void validateInvoiceDoc(UUID vehicleId, UUID invoiceDocId) {
        if (invoiceDocId != null && !documentAccessApi.isActiveDocumentForVehicle(vehicleId, invoiceDocId)) {
            throw DomainException.badRequest("Attached invoice document was not found or is not active for this vehicle");
        }
    }

    private static BigDecimal normalizeCost(BigDecimal totalCost) {
        return totalCost != null
            ? totalCost.setScale(2, RoundingMode.HALF_UP)
            : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    }

    record MaintenanceCommand(
        MaintenanceCategory category,
        String title,
        String description,
        LocalDate serviceDate,
        Long odometerAtService,
        String providerName,
        String providerLocation,
        BigDecimal totalCost,
        UUID invoiceDocId,
        LocalDate nextDueDate,
        Long nextDueOdometer
    ) {
    }

    record MaintenanceRecordResponse(
        UUID id,
        UUID vehicleId,
        MaintenanceCategory category,
        String title,
        String description,
        LocalDate serviceDate,
        Long odometerAtService,
        String providerName,
        String providerLocation,
        BigDecimal totalCost,
        UUID invoiceDocId,
        LocalDate nextDueDate,
        Long nextDueOdometer,
        Instant createdAt
    ) {
        static MaintenanceRecordResponse from(MaintenanceRecordEntity entity) {
            return new MaintenanceRecordResponse(
                entity.getId(),
                entity.getVehicleId(),
                entity.getCategory(),
                entity.getTitle(),
                entity.getDescription(),
                entity.getServiceDate(),
                entity.getOdometerAtService(),
                entity.getProviderName(),
                entity.getProviderLocation(),
                entity.getTotalCost(),
                entity.getInvoiceDocId(),
                entity.getNextDueDate(),
                entity.getNextDueOdometer(),
                entity.getCreatedAt()
            );
        }
    }

    record ComponentHealthCommand(
        ComponentType componentType,
        String brandModel,
        LocalDate installedDate,
        Long installedOdometer,
        ComponentConditionStatus conditionStatus,
        LocalDate warrantyExpiryDate,
        String notes,
        Long expectedIntervalKm,
        Integer expectedIntervalMonths,
        BigDecimal replacementCost,
        LocalDate lastInspectedDate
    ) {
    }

    record ComponentHealthResponse(
        UUID id,
        UUID vehicleId,
        ComponentType componentType,
        String brandModel,
        LocalDate installedDate,
        Long installedOdometer,
        ComponentConditionStatus conditionStatus,
        LocalDate warrantyExpiryDate,
        String notes,
        Long expectedIntervalKm,
        Integer expectedIntervalMonths,
        BigDecimal replacementCost,
        LocalDate lastInspectedDate,
        Instant updatedAt
    ) {
        static ComponentHealthResponse from(ComponentHealthEntity entity) {
            return new ComponentHealthResponse(
                entity.getId(),
                entity.getVehicleId(),
                entity.getComponentType(),
                entity.getBrandModel(),
                entity.getInstalledDate(),
                entity.getInstalledOdometer(),
                entity.getConditionStatus(),
                entity.getWarrantyExpiryDate(),
                entity.getNotes(),
                entity.getExpectedIntervalKm(),
                entity.getExpectedIntervalMonths(),
                entity.getReplacementCost(),
                entity.getLastInspectedDate(),
                entity.getUpdatedAt()
            );
        }
    }

    record ComponentInspectionCommand(
        LocalDate inspectedDate,
        Long odometerAtInspection,
        ComponentConditionStatus conditionStatus,
        String notes,
        BigDecimal inspectionCost
    ) {
    }

    record ComponentInspectionResponse(
        UUID id,
        UUID componentId,
        UUID vehicleId,
        LocalDate inspectedDate,
        Long odometerAtInspection,
        ComponentConditionStatus conditionStatus,
        String notes,
        BigDecimal inspectionCost,
        Instant createdAt
    ) {
        static ComponentInspectionResponse from(ComponentInspectionEntity entity) {
            return new ComponentInspectionResponse(
                entity.getId(),
                entity.getComponentId(),
                entity.getVehicleId(),
                entity.getInspectedDate(),
                entity.getOdometerAtInspection(),
                entity.getConditionStatus(),
                entity.getNotes(),
                entity.getInspectionCost(),
                entity.getCreatedAt()
            );
        }
    }
}
