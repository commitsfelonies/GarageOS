package com.garageos.catalogue.internal;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.garageos.catalogue.AssetAvailabilityStatus;
import com.garageos.catalogue.BodyStyle;
import com.garageos.catalogue.CatalogueReadApi;
import com.garageos.shared.web.DomainException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
class CatalogueService implements CatalogueReadApi {

    private static final TypeReference<List<String>> STRING_LIST = new TypeReference<>() {};

    private final VehicleCatalogueModelRepository modelRepository;
    private final Vehicle3dAssetRepository assetRepository;
    private final Missing3dModelRequestRepository missingRequestRepository;
    private final ObjectMapper objectMapper;

    CatalogueService(
        VehicleCatalogueModelRepository modelRepository,
        Vehicle3dAssetRepository assetRepository,
        Missing3dModelRequestRepository missingRequestRepository,
        ObjectMapper objectMapper
    ) {
        this.modelRepository = modelRepository;
        this.assetRepository = assetRepository;
        this.missingRequestRepository = missingRequestRepository;
        this.objectMapper = objectMapper;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<CatalogueModelSummary> findModel(UUID catalogueModelId) {
        if (catalogueModelId == null) {
            return Optional.empty();
        }
        return modelRepository.findById(catalogueModelId).map(model -> {
            Optional<Vehicle3dAssetEntity> bestAsset = pickBestAsset(assetRepository.findByCatalogueModelId(model.getId()));
            return new CatalogueModelSummary(
                model.getId(),
                model.getManufacturer(),
                model.getModel(),
                model.getGeneration(),
                model.getBodyStyle(),
                model.getVehicleType(),
                model.getPhotoUrl(),
                bestAsset.map(Vehicle3dAssetEntity::getAssetLocation).orElse(null),
                bestAsset.map(Vehicle3dAssetEntity::getAvailabilityStatus).orElse(AssetAvailabilityStatus.MISSING)
            );
        });
    }

    @Override
    public ParsedRtoPrefix parseIndianRegistration(String rawRegistration) {
        return IndianRtoPrefixParser.parse(rawRegistration);
    }

    @Transactional(readOnly = true)
    List<CatalogueModelDto> searchModels(String query, String manufacturer, BodyStyle bodyStyle) {
        String normalizedQuery = query != null && !query.isBlank() ? query.trim().toLowerCase() : null;
        String normalizedManufacturer = manufacturer != null && !manufacturer.isBlank() ? manufacturer.trim() : null;
        List<VehicleCatalogueModelEntity> models = modelRepository.findAllByOrderByManufacturerAscModelAscYearFromDesc()
            .stream()
            .filter(m -> normalizedManufacturer == null || m.getManufacturer().equalsIgnoreCase(normalizedManufacturer))
            .filter(m -> bodyStyle == null || m.getBodyStyle() == bodyStyle)
            .filter(m -> {
                if (normalizedQuery == null) {
                    return true;
                }
                String haystack = (m.getManufacturer() + " " + m.getModel() + " " + m.getGeneration()
                    + " " + (m.getVariantsJson() != null ? m.getVariantsJson() : "")).toLowerCase();
                return haystack.contains(normalizedQuery);
            })
            .toList();
        if (models.isEmpty()) {
            return List.of();
        }

        List<UUID> ids = models.stream().map(VehicleCatalogueModelEntity::getId).toList();
        Map<UUID, List<Vehicle3dAssetEntity>> assetsByModel = assetRepository.findByCatalogueModelIdIn(ids).stream()
            .collect(Collectors.groupingBy(Vehicle3dAssetEntity::getCatalogueModelId));

        return models.stream()
            .map(m -> toDto(m, pickBestAsset(assetsByModel.getOrDefault(m.getId(), List.of()))))
            .toList();
    }

    @Transactional(readOnly = true)
    List<String> listManufacturers() {
        return modelRepository.findDistinctManufacturers();
    }

    @Transactional(readOnly = true)
    CatalogueModelDto getModel(UUID modelId) {
        VehicleCatalogueModelEntity model = modelRepository.findById(modelId)
            .orElseThrow(() -> DomainException.notFound("Catalogue model not found"));
        Optional<Vehicle3dAssetEntity> bestAsset = pickBestAsset(assetRepository.findByCatalogueModelId(modelId));
        return toDto(model, bestAsset);
    }

    @Transactional
    CatalogueModelDto createModel(CreateCatalogueModelCommand cmd) {
        if (modelRepository.findByManufacturerIgnoreCaseAndModelIgnoreCaseAndGenerationIgnoreCase(
            cmd.manufacturer().trim(),
            cmd.model().trim(),
            cmd.generation().trim()
        ).isPresent()) {
            throw DomainException.conflict("Catalogue entry for this manufacturer, model, and generation already exists");
        }
        VehicleCatalogueModelEntity saved = modelRepository.save(new VehicleCatalogueModelEntity(
            cmd.manufacturer(),
            cmd.model(),
            cmd.generation(),
            cmd.yearFrom(),
            cmd.yearTo(),
            writeStringList(cmd.variants()),
            cmd.bodyStyle(),
            cmd.vehicleType(),
            writeStringList(cmd.fuelTypes()),
            writeStringList(cmd.transmissions()),
            cmd.engineSpecs(),
            writeStringList(cmd.exteriorColors()),
            cmd.marketAvailability(),
            cmd.photoUrl()
        ));
        return toDto(saved, Optional.empty());
    }

    @Transactional
    AssetDto registerAsset(RegisterAssetCommand cmd) {
        VehicleCatalogueModelEntity model = modelRepository.findById(cmd.catalogueModelId())
            .orElseThrow(() -> DomainException.notFound("Catalogue model not found"));
        AssetAvailabilityStatus status = cmd.availabilityStatus() != null
            ? cmd.availabilityStatus()
            : AssetAvailabilityStatus.EXACT_MODEL;

        Vehicle3dAssetEntity saved = assetRepository.save(new Vehicle3dAssetEntity(
            model.getId(),
            cmd.generation() != null && !cmd.generation().isBlank() ? cmd.generation().trim() : model.getGeneration(),
            cmd.modelYearCompatibility(),
            cmd.assetLocation(),
            cmd.fileFormat(),
            cmd.compressionCodec(),
            cmd.licenseType(),
            cmd.licenseInfo(),
            status,
            cmd.qualityStatus()
        ));
        return AssetDto.from(saved, model);
    }

    @Transactional(readOnly = true)
    List<MissingModelDto> listMissingModelRequests() {
        return missingRequestRepository.findAllByOrderByRequestCountDescLastRequestedAtDesc().stream()
            .map(MissingModelDto::from)
            .toList();
    }

    @Transactional
    MissingModelDto recordMissingModelRequest(String manufacturer, String model, String generation, BodyStyle bodyStyle) {
        String normalizedGen = generation != null ? generation.trim() : "";
        String styleName = bodyStyle != null ? bodyStyle.name() : BodyStyle.OTHER.name();
        Optional<Missing3dModelRequestEntity> existing = missingRequestRepository
            .findByManufacturerIgnoreCaseAndModelIgnoreCaseAndGenerationIgnoreCase(
                manufacturer.trim(),
                model.trim(),
                normalizedGen
            );
        Missing3dModelRequestEntity entity;
        if (existing.isPresent()) {
            entity = existing.get();
            entity.incrementRequest();
        } else {
            entity = new Missing3dModelRequestEntity(manufacturer, model, normalizedGen, styleName);
        }
        return MissingModelDto.from(missingRequestRepository.save(entity));
    }

    private Optional<Vehicle3dAssetEntity> pickBestAsset(List<Vehicle3dAssetEntity> candidates) {
        if (candidates == null || candidates.isEmpty()) {
            return Optional.empty();
        }
        return candidates.stream()
            .sorted(Comparator
                .comparingInt((Vehicle3dAssetEntity a) -> availabilityPriority(a.getAvailabilityStatus()))
                .thenComparing(a -> a.getAssetLocation() == null || a.getAssetLocation().isBlank() ? 1 : 0))
            .findFirst();
    }

    private static int availabilityPriority(AssetAvailabilityStatus status) {
        if (status == null) {
            return 99;
        }
        return switch (status) {
            case EXACT_MODEL -> 0;
            case GENERATION_MATCH -> 1;
            case BODY_STYLE_FALLBACK -> 2;
            case MISSING -> 3;
        };
    }

    private CatalogueModelDto toDto(VehicleCatalogueModelEntity entity, Optional<Vehicle3dAssetEntity> assetOpt) {
        AssetDto assetDto = assetOpt
            .map(a -> AssetDto.from(a, entity))
            .orElseGet(() -> new AssetDto(
                null,
                entity.getId(),
                entity.getGeneration(),
                null,
                null,
                "GLB",
                "DRACO",
                "PENDING_LICENSE",
                "No custom 3D model available yet. Showing photograph primary fallback and optional generic body-style silhouette.",
                AssetAvailabilityStatus.MISSING,
                "UNAVAILABLE",
                entity.getBodyStyle(),
                entity.getPhotoUrl()
            ));

        return new CatalogueModelDto(
            entity.getId(),
            entity.getManufacturer(),
            entity.getModel(),
            entity.getGeneration(),
            entity.getYearFrom(),
            entity.getYearTo(),
            readStringList(entity.getVariantsJson()),
            entity.getBodyStyle(),
            entity.getVehicleType(),
            readStringList(entity.getFuelTypesJson()),
            readStringList(entity.getTransmissionsJson()),
            entity.getEngineSpecs(),
            readStringList(entity.getExteriorColorsJson()),
            entity.getMarketAvailability(),
            entity.getPhotoUrl(),
            assetDto
        );
    }

    private List<String> readStringList(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            return objectMapper.readValue(json, STRING_LIST);
        } catch (Exception ex) {
            return List.of();
        }
    }

    private String writeStringList(List<String> values) {
        try {
            return objectMapper.writeValueAsString(values != null ? values : List.of());
        } catch (Exception ex) {
            throw DomainException.badRequest("Invalid catalogue attribute list");
        }
    }

    record CreateCatalogueModelCommand(
        String manufacturer,
        String model,
        String generation,
        int yearFrom,
        Integer yearTo,
        List<String> variants,
        BodyStyle bodyStyle,
        String vehicleType,
        List<String> fuelTypes,
        List<String> transmissions,
        String engineSpecs,
        List<String> exteriorColors,
        String marketAvailability,
        String photoUrl
    ) {
    }

    record RegisterAssetCommand(
        UUID catalogueModelId,
        String generation,
        String modelYearCompatibility,
        String assetLocation,
        String fileFormat,
        String compressionCodec,
        String licenseType,
        String licenseInfo,
        AssetAvailabilityStatus availabilityStatus,
        String qualityStatus
    ) {
    }

    record CatalogueModelDto(
        UUID id,
        String manufacturer,
        String model,
        String generation,
        int yearFrom,
        Integer yearTo,
        List<String> variants,
        BodyStyle bodyStyle,
        String vehicleType,
        List<String> fuelTypes,
        List<String> transmissions,
        String engineSpecs,
        List<String> exteriorColors,
        String marketAvailability,
        String photoUrl,
        AssetDto asset3d
    ) {
    }

    record AssetDto(
        UUID id,
        UUID catalogueModelId,
        String generation,
        String modelYearCompatibility,
        String assetLocation,
        String fileFormat,
        String compressionCodec,
        String licenseType,
        String licenseInfo,
        AssetAvailabilityStatus availabilityStatus,
        String qualityStatus,
        BodyStyle fallbackBodyStyle,
        String fallbackPhotoUrl
    ) {
        static AssetDto from(Vehicle3dAssetEntity asset, VehicleCatalogueModelEntity model) {
            return new AssetDto(
                asset.getId(),
                asset.getCatalogueModelId(),
                asset.getGeneration(),
                asset.getModelYearCompatibility(),
                asset.getAssetLocation(),
                asset.getFileFormat(),
                asset.getCompressionCodec(),
                asset.getLicenseType(),
                asset.getLicenseInfo(),
                asset.getAvailabilityStatus(),
                asset.getQualityStatus(),
                model.getBodyStyle(),
                model.getPhotoUrl()
            );
        }
    }

    record MissingModelDto(
        UUID id,
        String manufacturer,
        String model,
        String generation,
        String bodyStyle,
        int requestCount,
        Instant lastRequestedAt
    ) {
        static MissingModelDto from(Missing3dModelRequestEntity entity) {
            return new MissingModelDto(
                entity.getId(),
                entity.getManufacturer(),
                entity.getModel(),
                entity.getGeneration(),
                entity.getBodyStyle(),
                entity.getRequestCount(),
                entity.getLastRequestedAt()
            );
        }
    }
}
