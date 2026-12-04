package com.garageos.garage.internal;

import com.garageos.catalogue.CatalogueReadApi;
import com.garageos.garage.FuelType;
import com.garageos.garage.TransmissionType;
import com.garageos.garage.ValuationSource;
import com.garageos.garage.VehicleAccessApi;
import com.garageos.garage.VehicleOdometerUpdatedEvent;
import com.garageos.garage.VehicleShareAccessLevel;
import com.garageos.garage.VehicleStatus;
import com.garageos.garage.VehicleType;
import com.garageos.identity.AccessLevel;
import com.garageos.identity.AccountAccessApi;
import com.garageos.shared.audit.AuditService;
import com.garageos.shared.security.PiiMasker;
import com.garageos.shared.web.DomainException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
class VehicleService implements VehicleAccessApi {

    private static final long FAST_JUMP_KM = 5_000L;
    private static final long HIGH_DAILY_RATE_KM = 1_500L;
    private static final long HIGH_RATE_MIN_DELTA_KM = 3_000L;

    private final VehicleRepository vehicleRepository;
    private final OdometerLogRepository odometerLogRepository;
    private final VehicleAssignmentRepository assignmentRepository;
    private final EmergencyInfoRepository emergencyInfoRepository;
    private final VehicleShareRepository vehicleShareRepository;
    private final VehicleValuationRepository valuationRepository;
    private final AccountAccessApi accountAccessApi;
    private final ApplicationEventPublisher eventPublisher;
    private final AuditService auditService;
    private CatalogueReadApi catalogueReadApi;

    VehicleService(
        VehicleRepository vehicleRepository,
        OdometerLogRepository odometerLogRepository,
        VehicleAssignmentRepository assignmentRepository,
        EmergencyInfoRepository emergencyInfoRepository,
        VehicleShareRepository vehicleShareRepository,
        VehicleValuationRepository valuationRepository,
        AccountAccessApi accountAccessApi,
        ApplicationEventPublisher eventPublisher,
        AuditService auditService
    ) {
        this.vehicleRepository = vehicleRepository;
        this.odometerLogRepository = odometerLogRepository;
        this.assignmentRepository = assignmentRepository;
        this.emergencyInfoRepository = emergencyInfoRepository;
        this.vehicleShareRepository = vehicleShareRepository;
        this.valuationRepository = valuationRepository;
        this.accountAccessApi = accountAccessApi;
        this.eventPublisher = eventPublisher;
        this.auditService = auditService;
    }

    @Autowired(required = false)
    void setCatalogueReadApi(CatalogueReadApi catalogueReadApi) {
        this.catalogueReadApi = catalogueReadApi;
    }

    @Override
    public Optional<UUID> findAccountIdForVehicle(UUID vehicleId) {
        return vehicleRepository.findById(vehicleId).map(VehicleEntity::getAccountId);
    }

    @Override
    public boolean hasVehicleAccess(UUID userId, UUID vehicleId, AccessLevel level) {
        return vehicleRepository.findById(vehicleId)
            .map(v -> {
                if (!accountAccessApi.hasAccountAccess(userId, v.getAccountId(), AccessLevel.READ)) {
                    return false;
                }
                if (accountAccessApi.isAccountOwner(userId, v.getAccountId())) {
                    return true;
                }
                if (vehicleShareRepository != null) {
                    Optional<VehicleShareEntity> share = vehicleShareRepository.findByVehicleIdAndUserId(vehicleId, userId);
                    if (share.isPresent()) {
                        return share.get().getAccessLevel().satisfies(level);
                    }
                }
                return accountAccessApi.hasAccountAccess(userId, v.getAccountId(), level);
            })
            .orElse(false);
    }

    @Override
    @Transactional
    public void attachPrimaryPhoto(UUID vehicleId, UUID documentId) {
        VehicleEntity vehicle = vehicleRepository.findById(vehicleId)
            .orElseThrow(() -> DomainException.notFound("Vehicle not found"));
        vehicle.setPrimaryPhotoDocId(documentId);
        vehicleRepository.save(vehicle);
    }

    @Override
    @Transactional
    public void syncOdometerFromSource(
        UUID vehicleId,
        long readingValue,
        String sourceType,
        UUID sourceRefId,
        UUID actorUserId,
        Instant recordedAt
    ) {
        VehicleEntity vehicle = vehicleRepository.findById(vehicleId)
            .orElseThrow(() -> DomainException.notFound("Vehicle not found"));

        Instant effectiveTime = recordedAt != null ? recordedAt : Instant.now();
        OdometerAnomaly anomaly = evaluateAnomaly(vehicleId, readingValue, effectiveTime);

        if (readingValue > vehicle.getCurrentOdometer()) {
            vehicle.updateOdometer(readingValue);
            vehicleRepository.save(vehicle);
            eventPublisher.publishEvent(new VehicleOdometerUpdatedEvent(vehicleId, readingValue));
        }

        odometerLogRepository.save(new OdometerLogEntity(
            vehicleId,
            readingValue,
            sourceType,
            sourceRefId,
            actorUserId,
            effectiveTime,
            null,
            anomaly.flagged(),
            anomaly.reason()
        ));
    }

    @Override
    public Optional<VehicleSummary> findVehicleSummary(UUID vehicleId) {
        return vehicleRepository.findById(vehicleId).map(v -> {
            Optional<VehicleAssignmentEntity> activeAssignment = assignmentRepository
                .findFirstByVehicleIdAndAssignedToIsNullOrderByAssignedFromDescCreatedAtDesc(v.getId());
            String assignedName = activeAssignment
                .flatMap(a -> resolveMemberName(v.getAccountId(), a.getAssignedUserId()))
                .orElse(null);
            return toSummary(v, activeAssignment.map(VehicleAssignmentEntity::getAssignedUserId).orElse(null), assignedName);
        });
    }

    @Override
    public Optional<VehicleSpecs> findVehicleSpecs(UUID vehicleId) {
        return vehicleRepository.findById(vehicleId).map(v -> new VehicleSpecs(
            v.getId(),
            v.getAccountId(),
            v.getVehicleType(),
            v.getManufacturer(),
            v.getModel(),
            v.getManufacturingYear(),
            v.getFuelType(),
            v.getTransmission(),
            v.getCurrentOdometer()
        ));
    }

    @Override
    public List<VehicleSummary> findActiveVehiclesByAccount(UUID accountId) {
        List<VehicleEntity> vehicles = vehicleRepository
            .findAllByAccountIdAndStatusOrderByCreatedAtDesc(accountId, VehicleStatus.ACTIVE);
        if (vehicles.isEmpty()) {
            return List.of();
        }
        Map<UUID, String> memberNames = accountAccessApi.listAccountMembers(accountId).stream()
            .collect(Collectors.toMap(
                AccountAccessApi.AccountMemberSummary::userId,
                AccountAccessApi.AccountMemberSummary::fullName,
                (a, b) -> a
            ));
        List<UUID> vehicleIds = vehicles.stream().map(VehicleEntity::getId).toList();
        Map<UUID, UUID> activeAssignees = new HashMap<>();
        for (VehicleAssignmentEntity a : assignmentRepository.findAllByVehicleIdInAndAssignedToIsNull(vehicleIds)) {
            activeAssignees.putIfAbsent(a.getVehicleId(), a.getAssignedUserId());
        }

        return vehicles.stream()
            .map(v -> {
                UUID assigneeId = activeAssignees.get(v.getId());
                return toSummary(v, assigneeId, assigneeId != null ? memberNames.get(assigneeId) : null);
            })
            .toList();
    }

    private Optional<String> resolveMemberName(UUID accountId, UUID userId) {
        return accountAccessApi.listAccountMembers(accountId).stream()
            .filter(m -> m.userId().equals(userId))
            .map(AccountAccessApi.AccountMemberSummary::fullName)
            .findFirst();
    }

    @Override
    public long findTrackedDistance(UUID vehicleId) {
        VehicleEntity vehicle = vehicleRepository.findById(vehicleId)
            .orElseThrow(() -> DomainException.notFound("Vehicle not found"));
        List<OdometerLogEntity> logs = odometerLogRepository.findAllByVehicleIdOrderByRecordedAtDesc(vehicleId);
        if (logs.isEmpty()) {
            return vehicle.getCurrentOdometer();
        }
        long earliest = Long.MAX_VALUE;
        for (OdometerLogEntity log : logs) {
            earliest = Math.min(earliest, log.getReadingValue());
            if ("CORRECTION".equals(log.getSourceType())) {
                break;
            }
        }
        if (earliest == Long.MAX_VALUE) {
            earliest = vehicle.getCurrentOdometer();
        }
        long span = vehicle.getCurrentOdometer() - earliest;
        return span > 0 ? span : vehicle.getCurrentOdometer();
    }

    @Override
    public List<OdometerPoint> listOdometerTimeline(UUID vehicleId) {
        List<OdometerLogEntity> desc = odometerLogRepository.findAllByVehicleIdOrderByRecordedAtDesc(vehicleId);
        List<OdometerLogEntity> slice = new ArrayList<>();
        for (OdometerLogEntity log : desc) {
            slice.add(log);
            if ("CORRECTION".equals(log.getSourceType())) {
                break;
            }
        }
        return slice.stream()
            .sorted(Comparator.comparing(OdometerLogEntity::getRecordedAt))
            .map(l -> new OdometerPoint(l.getReadingValue(), l.getRecordedAt(), l.getSourceType()))
            .toList();
    }

    @Override
    public Optional<ValuationSnapshot> findLatestValuation(UUID vehicleId) {
        if (valuationRepository == null) {
            return Optional.empty();
        }
        return valuationRepository
            .findTopByVehicleIdOrderByValuationDateDescCreatedAtDesc(vehicleId)
            .map(v -> new ValuationSnapshot(v.getEstimatedValue(), v.getValuationDate(), v.getValuationSource()));
    }

    private static VehicleSummary toSummary(VehicleEntity v, UUID assignedUserId, String assignedUserName) {
        String displayName = v.getNickname() != null && !v.getNickname().isBlank()
            ? v.getNickname()
            : v.getManufacturer() + " " + v.getModel();
        return new VehicleSummary(
            v.getId(),
            v.getAccountId(),
            displayName,
            v.getRegistrationNumber(),
            v.getCurrentOdometer(),
            v.getPurchaseDate(),
            v.getPurchasePrice(),
            assignedUserId,
            assignedUserName
        );
    }

    List<VehicleResponse> listVehicles(UUID userId, UUID accountId, VehicleStatus status) {
        List<VehicleEntity> entities;
        if (accountId != null) {
            if (!accountAccessApi.hasAccountAccess(userId, accountId, AccessLevel.READ)) {
                throw DomainException.forbidden("You do not have access to this account");
            }
            entities = status != null
                ? vehicleRepository.findAllByAccountIdAndStatusOrderByCreatedAtDesc(accountId, status)
                : vehicleRepository.findAllByAccountIdOrderByCreatedAtDesc(accountId);
        } else {
            Set<UUID> accountIds = accountAccessApi.listAccessibleAccountIds(userId);
            if (accountIds.isEmpty()) {
                return List.of();
            }
            entities = status != null
                ? vehicleRepository.findAllByAccountIdInAndStatusOrderByCreatedAtDesc(accountIds, status)
                : vehicleRepository.findAllByAccountIdInOrderByCreatedAtDesc(accountIds);
        }
        List<VehicleEntity> filtered = entities;
        if (vehicleShareRepository != null && !entities.isEmpty()) {
            List<UUID> ids = entities.stream().map(VehicleEntity::getId).toList();
            Map<UUID, VehicleShareAccessLevel> shareMap = vehicleShareRepository
                .findAllByUserIdAndVehicleIdIn(userId, ids)
                .stream()
                .collect(Collectors.toMap(VehicleShareEntity::getVehicleId, VehicleShareEntity::getAccessLevel, (a, b) -> a));
            filtered = entities.stream()
                .filter(v -> accountAccessApi.isAccountOwner(userId, v.getAccountId())
                    || shareMap.getOrDefault(v.getId(), VehicleShareAccessLevel.READ) != VehicleShareAccessLevel.NONE)
                .toList();
        }
        return filtered.stream()
            .map(v -> {
                boolean maskPii = !hasVehicleAccess(userId, v.getId(), AccessLevel.ADMIN);
                return toResponse(v, maskPii);
            })
            .toList();
    }

    VehicleResponse getVehicle(UUID vehicleId) {
        return vehicleRepository.findById(vehicleId)
            .map(v -> toResponse(v, false))
            .orElseThrow(() -> DomainException.notFound("Vehicle not found"));
    }

    VehicleResponse getVehicleForActor(UUID actorUserId, UUID vehicleId) {
        VehicleEntity vehicle = vehicleRepository.findById(vehicleId)
            .orElseThrow(() -> DomainException.notFound("Vehicle not found"));
        boolean maskPii = !hasVehicleAccess(actorUserId, vehicleId, AccessLevel.ADMIN);
        return toResponse(vehicle, maskPii);
    }

    @Transactional
    VehicleResponse createVehicle(UUID userId, CreateVehicleCommand cmd) {
        if (!accountAccessApi.hasAccountAccess(userId, cmd.accountId(), AccessLevel.WRITE)) {
            throw DomainException.forbidden("You do not have permission to add vehicles to this account");
        }

        VehicleEntity entity = new VehicleEntity(
            cmd.accountId(),
            cmd.vehicleType(),
            cmd.nickname(),
            cmd.manufacturer(),
            cmd.model(),
            cmd.variant(),
            cmd.manufacturingYear(),
            cmd.fuelType(),
            cmd.transmission(),
            cmd.registrationNumber(),
            cmd.vin(),
            cmd.currentOdometer(),
            cmd.purchaseDate(),
            cmd.purchasePrice()
        );
        applyCatalogueAndRtoMetadata(
            entity,
            cmd.catalogueModelId(),
            cmd.generation(),
            cmd.bodyStyle(),
            cmd.exteriorColor(),
            cmd.registrationNumber()
        );
        VehicleEntity saved = vehicleRepository.save(entity);

        odometerLogRepository.save(new OdometerLogEntity(
            saved.getId(),
            saved.getCurrentOdometer(),
            "INITIAL",
            saved.getId(),
            userId,
            Instant.now()
        ));

        return toResponse(saved, false);
    }

    @Transactional
    VehicleResponse updateVehicle(UUID vehicleId, UpdateVehicleCommand cmd) {
        VehicleEntity vehicle = vehicleRepository.findById(vehicleId)
            .orElseThrow(() -> DomainException.notFound("Vehicle not found"));

        vehicle.updateDetails(
            cmd.vehicleType(),
            cmd.nickname(),
            cmd.manufacturer(),
            cmd.model(),
            cmd.variant(),
            cmd.manufacturingYear(),
            cmd.fuelType(),
            cmd.transmission(),
            cmd.registrationNumber(),
            cmd.vin(),
            cmd.purchaseDate(),
            cmd.purchasePrice(),
            cmd.status()
        );
        applyCatalogueAndRtoMetadata(
            vehicle,
            cmd.catalogueModelId(),
            cmd.generation(),
            cmd.bodyStyle(),
            cmd.exteriorColor(),
            cmd.registrationNumber()
        );

        return toResponse(vehicleRepository.save(vehicle), false);
    }

    private void applyCatalogueAndRtoMetadata(
        VehicleEntity entity,
        UUID catalogueModelId,
        String generation,
        String bodyStyle,
        String exteriorColor,
        String registrationNumber
    ) {
        String effectiveGeneration = generation;
        String effectiveBodyStyle = bodyStyle;
        String rtoState = null;
        String rtoOffice = null;

        if (catalogueReadApi != null) {
            if (catalogueModelId != null) {
                Optional<CatalogueReadApi.CatalogueModelSummary> summary = catalogueReadApi.findModel(catalogueModelId);
                if (summary.isPresent()) {
                    if (effectiveGeneration == null || effectiveGeneration.isBlank()) {
                        effectiveGeneration = summary.get().generation();
                    }
                    if (effectiveBodyStyle == null || effectiveBodyStyle.isBlank()) {
                        effectiveBodyStyle = summary.get().bodyStyle().name();
                    }
                }
            }
            if (registrationNumber != null && !registrationNumber.isBlank()) {
                CatalogueReadApi.ParsedRtoPrefix parsed = catalogueReadApi.parseIndianRegistration(registrationNumber);
                rtoState = parsed.stateName();
                rtoOffice = parsed.rtoOffice();
            }
        }

        if (effectiveBodyStyle == null || effectiveBodyStyle.isBlank()) {
            effectiveBodyStyle = inferBodyStyle(entity.getVehicleType());
        }

        entity.updateCatalogueAndRtoMetadata(
            catalogueModelId,
            effectiveGeneration,
            effectiveBodyStyle,
            exteriorColor,
            rtoState,
            rtoOffice
        );
    }

    private VehicleResponse toResponse(VehicleEntity entity, boolean maskSensitivePii) {
        CatalogueReadApi.CatalogueModelSummary catalogueSummary = null;
        if (catalogueReadApi != null && entity.getCatalogueModelId() != null) {
            catalogueSummary = catalogueReadApi.findModel(entity.getCatalogueModelId()).orElse(null);
        }
        String effectiveBodyStyle = entity.getBodyStyle();
        if ((effectiveBodyStyle == null || effectiveBodyStyle.isBlank()) && catalogueSummary != null) {
            effectiveBodyStyle = catalogueSummary.bodyStyle().name();
        }
        if (effectiveBodyStyle == null || effectiveBodyStyle.isBlank()) {
            effectiveBodyStyle = inferBodyStyle(entity.getVehicleType());
        }
        String assetLocation = catalogueSummary != null ? catalogueSummary.assetLocation() : null;
        String assetAvailability = catalogueSummary != null
            ? catalogueSummary.assetAvailabilityStatus().name()
            : "MISSING";
        String cataloguePhotoUrl = catalogueSummary != null ? catalogueSummary.photoUrl() : null;

        return VehicleResponse.from(
            entity,
            maskSensitivePii,
            effectiveBodyStyle,
            assetLocation,
            assetAvailability,
            cataloguePhotoUrl
        );
    }

    private static String inferBodyStyle(VehicleType vehicleType) {
        if (vehicleType == null) {
            return "OTHER";
        }
        return switch (vehicleType) {
            case SUV -> "SUV";
            case MOTORCYCLE -> "MOTORCYCLE";
            case SCOOTER -> "SCOOTER";
            case TRUCK -> "PICKUP";
            case CAR, EV, OTHER -> "OTHER";
        };
    }

    @Transactional
    void archiveVehicle(UUID vehicleId) {
        VehicleEntity vehicle = vehicleRepository.findById(vehicleId)
            .orElseThrow(() -> DomainException.notFound("Vehicle not found"));
        vehicle.archive();
        vehicleRepository.save(vehicle);
    }

    List<OdometerLogResponse> listOdometerLogs(UUID vehicleId) {
        return odometerLogRepository.findAllByVehicleIdOrderByRecordedAtDesc(vehicleId).stream()
            .map(OdometerLogResponse::from)
            .toList();
    }

    @Transactional
    OdometerLogResponse recordOdometerReading(UUID userId, UUID vehicleId, long readingValue, Instant recordedAt) {
        VehicleEntity vehicle = vehicleRepository.findById(vehicleId)
            .orElseThrow(() -> DomainException.notFound("Vehicle not found"));

        if (readingValue < vehicle.getCurrentOdometer()) {
            throw DomainException.conflict(
                "Odometer reading (" + readingValue + ") cannot be lower than current reading (" + vehicle.getCurrentOdometer() + ")"
            );
        }
        if (readingValue == vehicle.getCurrentOdometer()) {
            throw DomainException.conflict(
                "Duplicate odometer reading (" + readingValue + ") matches the current odometer."
            );
        }

        Instant effectiveTime = recordedAt != null ? recordedAt : Instant.now();
        OdometerAnomaly anomaly = evaluateAnomaly(vehicleId, readingValue, effectiveTime);

        vehicle.updateOdometer(readingValue);
        vehicleRepository.save(vehicle);
        eventPublisher.publishEvent(new VehicleOdometerUpdatedEvent(vehicleId, readingValue));

        OdometerLogEntity savedLog = odometerLogRepository.save(new OdometerLogEntity(
            vehicleId,
            readingValue,
            "MANUAL",
            null,
            userId,
            effectiveTime,
            null,
            anomaly.flagged(),
            anomaly.reason()
        ));

        if (anomaly.flagged() && auditService != null) {
            auditService.record(
                vehicle.getAccountId(),
                userId,
                "ODOMETER_LOG",
                savedLog.getId(),
                "ODOMETER_ANOMALY_DETECTED",
                "{\"readingValue\":" + readingValue + "}"
            );
        }

        return OdometerLogResponse.from(savedLog);
    }

    @Transactional
    OdometerLogResponse correctOdometerReading(
        UUID actorUserId,
        UUID vehicleId,
        long correctedReading,
        String reason
    ) {
        VehicleEntity vehicle = vehicleRepository.findById(vehicleId)
            .orElseThrow(() -> DomainException.notFound("Vehicle not found"));

        long previousReading = vehicle.getCurrentOdometer();
        String trimmedReason = reason.trim();
        vehicle.updateOdometer(correctedReading);
        vehicleRepository.save(vehicle);
        eventPublisher.publishEvent(new VehicleOdometerUpdatedEvent(vehicleId, correctedReading));

        OdometerLogEntity savedLog = odometerLogRepository.save(new OdometerLogEntity(
            vehicleId,
            correctedReading,
            "CORRECTION",
            null,
            actorUserId,
            Instant.now(),
            trimmedReason,
            true,
            "Admin correction (" + previousReading + " -> " + correctedReading + "): " + trimmedReason
        ));

        if (auditService != null) {
            auditService.record(
                vehicle.getAccountId(),
                actorUserId,
                "VEHICLE",
                vehicleId,
                "ODOMETER_CORRECTED",
                "{\"previous\":" + previousReading + ",\"corrected\":" + correctedReading + "}"
            );
        }

        return OdometerLogResponse.from(savedLog);
    }

    EmergencyInfoResponse getEmergencyInfo(UUID vehicleId) {
        vehicleRepository.findById(vehicleId)
            .orElseThrow(() -> DomainException.notFound("Vehicle not found"));
        return emergencyInfoRepository.findByVehicleId(vehicleId)
            .map(EmergencyInfoResponse::from)
            .orElseGet(() -> new EmergencyInfoResponse(
                vehicleId, null, null, null, null, null, null, null, null, null, null
            ));
    }

    @Transactional
    EmergencyInfoResponse upsertEmergencyInfo(UUID actorUserId, UUID vehicleId, EmergencyInfoCommand cmd) {
        VehicleEntity vehicle = vehicleRepository.findById(vehicleId)
            .orElseThrow(() -> DomainException.notFound("Vehicle not found"));

        EmergencyInfoEntity entity = emergencyInfoRepository.findByVehicleId(vehicleId)
            .orElseGet(() -> new EmergencyInfoEntity(vehicleId));
        entity.update(
            cmd.rsaProvider(),
            cmd.rsaPhone(),
            cmd.rsaMembershipNumber(),
            cmd.insuranceHelpline(),
            cmd.towingContactName(),
            cmd.towingPhone(),
            cmd.emergencyContactName(),
            cmd.emergencyContactPhone(),
            cmd.medicalNotes()
        );
        EmergencyInfoEntity saved = emergencyInfoRepository.save(entity);
        if (auditService != null) {
            auditService.record(vehicle.getAccountId(), actorUserId, "VEHICLE", vehicleId, "EMERGENCY_INFO_UPDATED", null);
        }
        return EmergencyInfoResponse.from(saved);
    }

    List<VehicleShareResponse> listVehicleShares(UUID vehicleId) {
        VehicleEntity vehicle = vehicleRepository.findById(vehicleId)
            .orElseThrow(() -> DomainException.notFound("Vehicle not found"));

        Map<UUID, AccountAccessApi.AccountMemberSummary> memberMap = accountAccessApi
            .listAccountMembers(vehicle.getAccountId())
            .stream()
            .collect(Collectors.toMap(AccountAccessApi.AccountMemberSummary::userId, m -> m, (a, b) -> a));

        return vehicleShareRepository.findAllByVehicleIdOrderByCreatedAtAsc(vehicleId).stream()
            .map(share -> {
                AccountAccessApi.AccountMemberSummary member = memberMap.get(share.getUserId());
                return new VehicleShareResponse(
                    share.getId(),
                    share.getVehicleId(),
                    share.getUserId(),
                    member != null ? member.fullName() : "Member",
                    member != null ? member.email() : null,
                    share.getAccessLevel(),
                    share.getCreatedAt()
                );
            })
            .toList();
    }

    @Transactional
    VehicleShareResponse upsertVehicleShare(
        UUID actorUserId,
        UUID vehicleId,
        UUID targetUserId,
        VehicleShareAccessLevel accessLevel
    ) {
        VehicleEntity vehicle = vehicleRepository.findById(vehicleId)
            .orElseThrow(() -> DomainException.notFound("Vehicle not found"));

        if (!accountAccessApi.hasAccountAccess(targetUserId, vehicle.getAccountId(), AccessLevel.READ)) {
            throw DomainException.badRequest("User must belong to the vehicle's account before configuring per-vehicle access");
        }
        if (accountAccessApi.isAccountOwner(targetUserId, vehicle.getAccountId())) {
            throw DomainException.badRequest("Account owners always retain full vehicle access");
        }

        VehicleShareEntity entity = vehicleShareRepository.findByVehicleIdAndUserId(vehicleId, targetUserId)
            .map(existing -> {
                existing.updateAccessLevel(accessLevel, actorUserId);
                return existing;
            })
            .orElseGet(() -> new VehicleShareEntity(vehicleId, targetUserId, accessLevel, actorUserId));
        VehicleShareEntity saved = vehicleShareRepository.save(entity);

        if (auditService != null) {
            auditService.record(
                vehicle.getAccountId(),
                actorUserId,
                "VEHICLE_SHARE",
                saved.getId(),
                "VEHICLE_SHARE_UPDATED",
                "{\"targetUserId\":\"" + targetUserId + "\",\"accessLevel\":\"" + accessLevel + "\"}"
            );
        }

        AccountAccessApi.AccountMemberSummary member = accountAccessApi.listAccountMembers(vehicle.getAccountId())
            .stream()
            .filter(m -> m.userId().equals(targetUserId))
            .findFirst()
            .orElse(null);

        return new VehicleShareResponse(
            saved.getId(),
            saved.getVehicleId(),
            saved.getUserId(),
            member != null ? member.fullName() : "Member",
            member != null ? member.email() : null,
            saved.getAccessLevel(),
            saved.getCreatedAt()
        );
    }

    @Transactional
    void removeVehicleShare(UUID actorUserId, UUID vehicleId, UUID targetUserId) {
        VehicleEntity vehicle = vehicleRepository.findById(vehicleId)
            .orElseThrow(() -> DomainException.notFound("Vehicle not found"));
        vehicleShareRepository.findByVehicleIdAndUserId(vehicleId, targetUserId).ifPresent(share -> {
            vehicleShareRepository.delete(share);
            if (auditService != null) {
                auditService.record(
                    vehicle.getAccountId(),
                    actorUserId,
                    "VEHICLE_SHARE",
                    share.getId(),
                    "VEHICLE_SHARE_REMOVED",
                    "{\"targetUserId\":\"" + targetUserId + "\"}"
                );
            }
        });
    }

    private OdometerAnomaly evaluateAnomaly(UUID vehicleId, long readingValue, Instant recordedAt) {
        Optional<OdometerLogEntity> latestOpt = odometerLogRepository.findTopByVehicleIdOrderByRecordedAtDesc(vehicleId);
        if (latestOpt.isEmpty()) {
            return new OdometerAnomaly(false, null);
        }
        OdometerLogEntity previous = latestOpt.get();
        long delta = readingValue - previous.getReadingValue();
        if (delta <= 0) {
            return new OdometerAnomaly(false, null);
        }
        long elapsedHours = Math.max(0L, Duration.between(previous.getRecordedAt(), recordedAt).toHours());
        if (elapsedHours < 24L && delta > FAST_JUMP_KM) {
            return new OdometerAnomaly(
                true,
                "Unusual jump of " + delta + " within " + Math.max(1L, elapsedHours) + " hour(s)"
            );
        }
        if (elapsedHours >= 24L && delta > HIGH_RATE_MIN_DELTA_KM) {
            double days = elapsedHours / 24.0;
            double ratePerDay = delta / days;
            if (ratePerDay > HIGH_DAILY_RATE_KM) {
                return new OdometerAnomaly(
                    true,
                    "Unusually high average usage (~" + Math.round(ratePerDay) + "/day over " + Math.round(days) + " day(s))"
                );
            }
        }
        return new OdometerAnomaly(false, null);
    }

    private record OdometerAnomaly(boolean flagged, String reason) {
    }

    List<VehicleAssignmentResponse> listAssignments(UUID vehicleId) {
        VehicleEntity vehicle = vehicleRepository.findById(vehicleId)
            .orElseThrow(() -> DomainException.notFound("Vehicle not found"));

        Map<UUID, AccountAccessApi.AccountMemberSummary> memberMap = accountAccessApi
            .listAccountMembers(vehicle.getAccountId())
            .stream()
            .collect(Collectors.toMap(
                AccountAccessApi.AccountMemberSummary::userId,
                m -> m,
                (a, b) -> a
            ));

        return assignmentRepository.findAllByVehicleIdOrderByAssignedFromDescCreatedAtDesc(vehicleId)
            .stream()
            .map(a -> {
                AccountAccessApi.AccountMemberSummary member = memberMap.get(a.getAssignedUserId());
                return new VehicleAssignmentResponse(
                    a.getId(),
                    a.getVehicleId(),
                    a.getAssignedUserId(),
                    member != null ? member.fullName() : "Member",
                    member != null ? member.email() : null,
                    a.getAssignedFrom(),
                    a.getAssignedTo(),
                    a.getNotes(),
                    a.getAssignedTo() == null
                );
            })
            .toList();
    }

    @Transactional
    VehicleAssignmentResponse assignVehicle(
        UUID actorUserId,
        UUID vehicleId,
        UUID assignedUserId,
        LocalDate assignedFrom,
        String notes
    ) {
        VehicleEntity vehicle = vehicleRepository.findById(vehicleId)
            .orElseThrow(() -> DomainException.notFound("Vehicle not found"));

        if (!accountAccessApi.hasAccountAccess(assignedUserId, vehicle.getAccountId(), AccessLevel.READ)) {
            throw DomainException.badRequest("Assignee must be a member of the vehicle's account");
        }

        LocalDate effectiveStart = assignedFrom != null ? assignedFrom : LocalDate.now();
        assignmentRepository
            .findFirstByVehicleIdAndAssignedToIsNullOrderByAssignedFromDescCreatedAtDesc(vehicleId)
            .ifPresent(active -> {
                active.close(effectiveStart);
                assignmentRepository.save(active);
            });

        VehicleAssignmentEntity saved = assignmentRepository.save(
            new VehicleAssignmentEntity(vehicleId, assignedUserId, effectiveStart, notes)
        );

        auditService.record(
            vehicle.getAccountId(),
            actorUserId,
            "VEHICLE_ASSIGNMENT",
            vehicleId,
            "VEHICLE_ASSIGNED",
            "{\"assignedUserId\":\"" + assignedUserId + "\"}"
        );

        AccountAccessApi.AccountMemberSummary member = accountAccessApi
            .listAccountMembers(vehicle.getAccountId())
            .stream()
            .filter(m -> m.userId().equals(assignedUserId))
            .findFirst()
            .orElse(null);

        return new VehicleAssignmentResponse(
            saved.getId(),
            saved.getVehicleId(),
            saved.getAssignedUserId(),
            member != null ? member.fullName() : "Member",
            member != null ? member.email() : null,
            saved.getAssignedFrom(),
            saved.getAssignedTo(),
            saved.getNotes(),
            true
        );
    }

    @Transactional
    void unassignVehicle(UUID actorUserId, UUID vehicleId) {
        VehicleEntity vehicle = vehicleRepository.findById(vehicleId)
            .orElseThrow(() -> DomainException.notFound("Vehicle not found"));

        assignmentRepository
            .findFirstByVehicleIdAndAssignedToIsNullOrderByAssignedFromDescCreatedAtDesc(vehicleId)
            .ifPresent(active -> {
                active.close(LocalDate.now());
                assignmentRepository.save(active);
                auditService.record(
                    vehicle.getAccountId(),
                    actorUserId,
                    "VEHICLE_ASSIGNMENT",
                    vehicleId,
                    "VEHICLE_UNASSIGNED",
                    "{\"previousUserId\":\"" + active.getAssignedUserId() + "\"}"
                );
            });
    }

    record VehicleAssignmentResponse(
        UUID id,
        UUID vehicleId,
        UUID assignedUserId,
        String assignedUserName,
        String assignedUserEmail,
        LocalDate assignedFrom,
        LocalDate assignedTo,
        String notes,
        boolean active
    ) {
    }

    record CreateVehicleCommand(
        UUID accountId,
        VehicleType vehicleType,
        String nickname,
        String manufacturer,
        String model,
        String variant,
        int manufacturingYear,
        FuelType fuelType,
        TransmissionType transmission,
        String registrationNumber,
        String vin,
        long currentOdometer,
        LocalDate purchaseDate,
        BigDecimal purchasePrice,
        UUID catalogueModelId,
        String generation,
        String bodyStyle,
        String exteriorColor
    ) {
        CreateVehicleCommand(
            UUID accountId,
            VehicleType vehicleType,
            String nickname,
            String manufacturer,
            String model,
            String variant,
            int manufacturingYear,
            FuelType fuelType,
            TransmissionType transmission,
            String registrationNumber,
            String vin,
            long currentOdometer,
            LocalDate purchaseDate,
            BigDecimal purchasePrice
        ) {
            this(
                accountId, vehicleType, nickname, manufacturer, model, variant,
                manufacturingYear, fuelType, transmission, registrationNumber,
                vin, currentOdometer, purchaseDate, purchasePrice,
                null, null, null, null
            );
        }
    }

    record UpdateVehicleCommand(
        VehicleType vehicleType,
        String nickname,
        String manufacturer,
        String model,
        String variant,
        int manufacturingYear,
        FuelType fuelType,
        TransmissionType transmission,
        String registrationNumber,
        String vin,
        LocalDate purchaseDate,
        BigDecimal purchasePrice,
        VehicleStatus status,
        UUID catalogueModelId,
        String generation,
        String bodyStyle,
        String exteriorColor
    ) {
        UpdateVehicleCommand(
            VehicleType vehicleType,
            String nickname,
            String manufacturer,
            String model,
            String variant,
            int manufacturingYear,
            FuelType fuelType,
            TransmissionType transmission,
            String registrationNumber,
            String vin,
            LocalDate purchaseDate,
            BigDecimal purchasePrice,
            VehicleStatus status
        ) {
            this(
                vehicleType, nickname, manufacturer, model, variant,
                manufacturingYear, fuelType, transmission, registrationNumber,
                vin, purchaseDate, purchasePrice, status,
                null, null, null, null
            );
        }
    }

    record VehicleResponse(
        UUID id,
        UUID accountId,
        VehicleType vehicleType,
        String nickname,
        String manufacturer,
        String model,
        String variant,
        int manufacturingYear,
        FuelType fuelType,
        TransmissionType transmission,
        String registrationNumber,
        String vin,
        long currentOdometer,
        LocalDate purchaseDate,
        BigDecimal purchasePrice,
        UUID primaryPhotoDocId,
        UUID catalogueModelId,
        String generation,
        String bodyStyle,
        String exteriorColor,
        String rtoState,
        String rtoOffice,
        String assetLocation,
        String assetAvailabilityStatus,
        String cataloguePhotoUrl,
        VehicleStatus status,
        Instant createdAt,
        Instant updatedAt
    ) {
        static VehicleResponse from(VehicleEntity entity) {
            return from(entity, false, entity.getBodyStyle(), null, "MISSING", null);
        }

        static VehicleResponse from(VehicleEntity entity, boolean maskSensitivePii) {
            return from(entity, maskSensitivePii, entity.getBodyStyle(), null, "MISSING", null);
        }

        static VehicleResponse from(
            VehicleEntity entity,
            boolean maskSensitivePii,
            String resolvedBodyStyle,
            String assetLocation,
            String assetAvailabilityStatus,
            String cataloguePhotoUrl
        ) {
            String exposedVin = maskSensitivePii
                ? PiiMasker.maskSensitiveCode(entity.getVin())
                : entity.getVin();
            return new VehicleResponse(
                entity.getId(),
                entity.getAccountId(),
                entity.getVehicleType(),
                entity.getNickname(),
                entity.getManufacturer(),
                entity.getModel(),
                entity.getVariant(),
                entity.getManufacturingYear(),
                entity.getFuelType(),
                entity.getTransmission(),
                entity.getRegistrationNumber(),
                exposedVin,
                entity.getCurrentOdometer(),
                entity.getPurchaseDate(),
                entity.getPurchasePrice(),
                entity.getPrimaryPhotoDocId(),
                entity.getCatalogueModelId(),
                entity.getGeneration(),
                resolvedBodyStyle != null ? resolvedBodyStyle : inferBodyStyle(entity.getVehicleType()),
                entity.getExteriorColor(),
                entity.getRtoState(),
                entity.getRtoOffice(),
                assetLocation,
                assetAvailabilityStatus,
                cataloguePhotoUrl,
                entity.getStatus(),
                entity.getCreatedAt(),
                entity.getUpdatedAt()
            );
        }
    }

    record OdometerLogResponse(
        UUID id,
        UUID vehicleId,
        long readingValue,
        String sourceType,
        UUID sourceRefId,
        UUID recordedByUserId,
        Instant recordedAt,
        String notes,
        boolean anomalyFlag,
        String anomalyReason
    ) {
        static OdometerLogResponse from(OdometerLogEntity entity) {
            return new OdometerLogResponse(
                entity.getId(),
                entity.getVehicleId(),
                entity.getReadingValue(),
                entity.getSourceType(),
                entity.getSourceRefId(),
                entity.getRecordedByUserId(),
                entity.getRecordedAt(),
                entity.getNotes(),
                entity.isAnomalyFlag(),
                entity.getAnomalyReason()
            );
        }
    }

    record EmergencyInfoCommand(
        String rsaProvider,
        String rsaPhone,
        String rsaMembershipNumber,
        String insuranceHelpline,
        String towingContactName,
        String towingPhone,
        String emergencyContactName,
        String emergencyContactPhone,
        String medicalNotes
    ) {
    }

    record EmergencyInfoResponse(
        UUID vehicleId,
        String rsaProvider,
        String rsaPhone,
        String rsaMembershipNumber,
        String insuranceHelpline,
        String towingContactName,
        String towingPhone,
        String emergencyContactName,
        String emergencyContactPhone,
        String medicalNotes,
        Instant updatedAt
    ) {
        static EmergencyInfoResponse from(EmergencyInfoEntity e) {
            return new EmergencyInfoResponse(
                e.getVehicleId(),
                e.getRsaProvider(),
                e.getRsaPhone(),
                e.getRsaMembershipNumber(),
                e.getInsuranceHelpline(),
                e.getTowingContactName(),
                e.getTowingPhone(),
                e.getEmergencyContactName(),
                e.getEmergencyContactPhone(),
                e.getMedicalNotes(),
                e.getUpdatedAt()
            );
        }
    }

    ValuationSummaryResponse getValuationSummary(UUID vehicleId) {
        VehicleEntity vehicle = vehicleRepository.findById(vehicleId)
            .orElseThrow(() -> DomainException.notFound("Vehicle not found"));

        List<ValuationResponse> history = valuationRepository
            .findAllByVehicleIdOrderByValuationDateDescCreatedAtDesc(vehicleId)
            .stream()
            .map(ValuationResponse::from)
            .toList();

        BigDecimal purchasePrice = vehicle.getPurchasePrice();
        LocalDate purchaseDate = vehicle.getPurchaseDate();
        ValuationResponse latest = history.isEmpty() ? null : history.getFirst();

        BigDecimal currentEffectiveValue = latest != null ? latest.estimatedValue() : null;
        BigDecimal heuristicValue = null;
        BigDecimal heuristicRangeMin = null;
        BigDecimal heuristicRangeMax = null;
        ValuationHeuristicBreakdown heuristicBreakdown = null;
        if (purchasePrice != null) {
            int yearsOwned = purchaseDate != null
                ? Math.max(0, (int) ChronoUnit.YEARS.between(purchaseDate, LocalDate.now()))
                : Math.max(0, LocalDate.now().getYear() - vehicle.getManufacturingYear());
            double ageFactor = Math.max(0.25, Math.pow(0.88, yearsOwned));
            long annualKm = vehicle.getCurrentOdometer() / Math.max(1, yearsOwned);
            double mileageAdjustment = annualKm > 15_000
                ? Math.max(0.90, 1.0 - ((annualKm - 15_000) / 100_000.0))
                : (annualKm < 8_000 && yearsOwned >= 1 ? 1.04 : 1.0);
            double combinedFactor = Math.max(0.22, ageFactor * mileageAdjustment);
            heuristicValue = purchasePrice.multiply(BigDecimal.valueOf(combinedFactor)).setScale(2, RoundingMode.HALF_UP);
            heuristicRangeMin = heuristicValue.multiply(BigDecimal.valueOf(0.92)).setScale(2, RoundingMode.HALF_UP);
            heuristicRangeMax = heuristicValue.multiply(BigDecimal.valueOf(1.08)).setScale(2, RoundingMode.HALF_UP);
            heuristicBreakdown = new ValuationHeuristicBreakdown(
                yearsOwned,
                Math.round(ageFactor * 1000.0) / 1000.0,
                Math.round(mileageAdjustment * 1000.0) / 1000.0,
                annualKm,
                "Age (~12%/yr) + Odometer intensity heuristic (non-appraisal)"
            );
        }

        BigDecimal totalDepreciation = null;
        BigDecimal depreciationPercent = null;
        BigDecimal annualisedDepreciation = null;
        BigDecimal valueToCompare = currentEffectiveValue != null ? currentEffectiveValue : heuristicValue;

        if (purchasePrice != null && purchasePrice.compareTo(BigDecimal.ZERO) > 0 && valueToCompare != null) {
            totalDepreciation = purchasePrice.subtract(valueToCompare).setScale(2, RoundingMode.HALF_UP);
            depreciationPercent = totalDepreciation
                .multiply(BigDecimal.valueOf(100))
                .divide(purchasePrice, 1, RoundingMode.HALF_UP);
            long daysOwned = purchaseDate != null ? ChronoUnit.DAYS.between(purchaseDate, LocalDate.now()) : 0L;
            if (daysOwned >= 90) {
                double years = daysOwned / 365.25;
                annualisedDepreciation = BigDecimal.valueOf(totalDepreciation.doubleValue() / years)
                    .setScale(2, RoundingMode.HALF_UP);
            }
        }

        return new ValuationSummaryResponse(
            vehicleId,
            purchasePrice,
            purchaseDate,
            latest,
            heuristicValue,
            heuristicRangeMin,
            heuristicRangeMax,
            heuristicBreakdown,
            totalDepreciation,
            depreciationPercent,
            annualisedDepreciation,
            latest != null
                ? "Comparing purchase price against " + latest.valuationSource() + " valuation."
                : "Age + odometer heuristic estimate (~12%/yr baseline +/- 8% range) — not a verified market appraisal.",
            history
        );
    }

    @Transactional
    ValuationResponse recordValuation(UUID actorUserId, UUID vehicleId, RecordValuationCommand cmd) {
        VehicleEntity vehicle = vehicleRepository.findById(vehicleId)
            .orElseThrow(() -> DomainException.notFound("Vehicle not found"));

        ValuationSource source = cmd.valuationSource() != null
            ? cmd.valuationSource()
            : ValuationSource.USER_ESTIMATED;
        if (source == ValuationSource.VERIFIED_MARKET) {
            throw DomainException.badRequest(
                "Owner-entered valuations must use USER_ESTIMATED or IMPORTED provenance; VERIFIED_MARKET requires an authorised valuation integration."
            );
        }

        VehicleValuationEntity saved = valuationRepository.save(new VehicleValuationEntity(
            vehicleId,
            cmd.valuationDate(),
            cmd.estimatedValue().setScale(2, RoundingMode.HALF_UP),
            source,
            cmd.providerName(),
            cmd.notes(),
            actorUserId
        ));

        if (auditService != null) {
            auditService.record(
                vehicle.getAccountId(),
                actorUserId,
                "VEHICLE_VALUATION",
                saved.getId(),
                "VALUATION_RECORDED",
                "{\"value\":" + saved.getEstimatedValue() + ",\"source\":\"" + source.name() + "\"}"
            );
        }

        return ValuationResponse.from(saved);
    }

    record VehicleShareResponse(
        UUID id,
        UUID vehicleId,
        UUID userId,
        String userName,
        String userEmail,
        VehicleShareAccessLevel accessLevel,
        Instant createdAt
    ) {
    }

    record RecordValuationCommand(
        BigDecimal estimatedValue,
        LocalDate valuationDate,
        ValuationSource valuationSource,
        String providerName,
        String notes
    ) {
    }

    record ValuationResponse(
        UUID id,
        UUID vehicleId,
        LocalDate valuationDate,
        BigDecimal estimatedValue,
        ValuationSource valuationSource,
        String providerName,
        String notes,
        Instant createdAt
    ) {
        static ValuationResponse from(VehicleValuationEntity e) {
            return new ValuationResponse(
                e.getId(),
                e.getVehicleId(),
                e.getValuationDate(),
                e.getEstimatedValue(),
                e.getValuationSource(),
                e.getProviderName(),
                e.getNotes(),
                e.getCreatedAt()
            );
        }
    }

    record ValuationHeuristicBreakdown(
        int ageYears,
        double ageFactor,
        double mileageAdjustmentFactor,
        long estimatedAnnualKm,
        String methodology
    ) {
    }

    record ValuationSummaryResponse(
        UUID vehicleId,
        BigDecimal purchasePrice,
        LocalDate purchaseDate,
        ValuationResponse latestRecordedValuation,
        BigDecimal heuristicEstimatedValue,
        BigDecimal heuristicRangeMin,
        BigDecimal heuristicRangeMax,
        ValuationHeuristicBreakdown heuristicBreakdown,
        BigDecimal totalDepreciation,
        BigDecimal depreciationPercent,
        BigDecimal annualisedDepreciation,
        String valuationNote,
        List<ValuationResponse> history
    ) {
    }
}
