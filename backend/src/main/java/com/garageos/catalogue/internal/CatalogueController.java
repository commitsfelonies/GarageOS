package com.garageos.catalogue.internal;

import com.garageos.catalogue.AssetAvailabilityStatus;
import com.garageos.catalogue.BodyStyle;
import com.garageos.catalogue.CatalogueReadApi.ParsedRtoPrefix;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/catalogue")
class CatalogueController {

    private final CatalogueService catalogueService;

    CatalogueController(CatalogueService catalogueService) {
        this.catalogueService = catalogueService;
    }

    @GetMapping("/models")
    List<CatalogueService.CatalogueModelDto> searchModels(
        @RequestParam(required = false) String query,
        @RequestParam(required = false) String manufacturer,
        @RequestParam(required = false) BodyStyle bodyStyle
    ) {
        return catalogueService.searchModels(query, manufacturer, bodyStyle);
    }

    @GetMapping("/models/{modelId}")
    CatalogueService.CatalogueModelDto getModel(@PathVariable UUID modelId) {
        return catalogueService.getModel(modelId);
    }

    @GetMapping("/manufacturers")
    List<String> listManufacturers() {
        return catalogueService.listManufacturers();
    }

    @GetMapping("/rto-prefix")
    ParsedRtoPrefix parseRtoPrefix(@RequestParam String registration) {
        return catalogueService.parseIndianRegistration(registration);
    }

    @PostMapping("/models")
    ResponseEntity<CatalogueService.CatalogueModelDto> createModel(
        @Valid @RequestBody CreateCatalogueModelRequest request
    ) {
        CatalogueService.CatalogueModelDto created = catalogueService.createModel(
            new CatalogueService.CreateCatalogueModelCommand(
                request.manufacturer(),
                request.model(),
                request.generation(),
                request.yearFrom(),
                request.yearTo(),
                request.variants(),
                request.bodyStyle(),
                request.vehicleType(),
                request.fuelTypes(),
                request.transmissions(),
                request.engineSpecs(),
                request.exteriorColors(),
                request.marketAvailability(),
                request.photoUrl()
            )
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PostMapping("/assets")
    ResponseEntity<CatalogueService.AssetDto> registerAsset(
        @Valid @RequestBody RegisterAssetRequest request
    ) {
        CatalogueService.AssetDto saved = catalogueService.registerAsset(
            new CatalogueService.RegisterAssetCommand(
                request.catalogueModelId(),
                request.generation(),
                request.modelYearCompatibility(),
                request.assetLocation(),
                request.fileFormat(),
                request.compressionCodec(),
                request.licenseType(),
                request.licenseInfo(),
                request.availabilityStatus(),
                request.qualityStatus()
            )
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(saved);
    }

    @GetMapping("/missing-models")
    List<CatalogueService.MissingModelDto> listMissingModels() {
        return catalogueService.listMissingModelRequests();
    }

    @PostMapping("/missing-models")
    ResponseEntity<CatalogueService.MissingModelDto> reportMissingModel(
        @Valid @RequestBody ReportMissingModelRequest request
    ) {
        CatalogueService.MissingModelDto recorded = catalogueService.recordMissingModelRequest(
            request.manufacturer(),
            request.model(),
            request.generation(),
            request.bodyStyle()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(recorded);
    }

    record CreateCatalogueModelRequest(
        @NotBlank @Size(max = 100) String manufacturer,
        @NotBlank @Size(max = 100) String model,
        @NotBlank @Size(max = 100) String generation,
        @Min(1950) @Max(2100) int yearFrom,
        @Min(1950) @Max(2100) Integer yearTo,
        List<String> variants,
        @NotNull BodyStyle bodyStyle,
        @NotBlank @Size(max = 30) String vehicleType,
        List<String> fuelTypes,
        List<String> transmissions,
        @Size(max = 255) String engineSpecs,
        List<String> exteriorColors,
        @Size(max = 60) String marketAvailability,
        @Size(max = 500) String photoUrl
    ) {
    }

    record RegisterAssetRequest(
        @NotNull UUID catalogueModelId,
        @Size(max = 100) String generation,
        @Size(max = 50) String modelYearCompatibility,
        @NotBlank @Size(max = 500) String assetLocation,
        @Size(max = 20) String fileFormat,
        @Size(max = 30) String compressionCodec,
        @NotBlank @Size(max = 60) String licenseType,
        @Size(max = 500) String licenseInfo,
        AssetAvailabilityStatus availabilityStatus,
        @Size(max = 30) String qualityStatus
    ) {
    }

    record ReportMissingModelRequest(
        @NotBlank @Size(max = 100) String manufacturer,
        @NotBlank @Size(max = 100) String model,
        @Size(max = 100) String generation,
        BodyStyle bodyStyle
    ) {
    }
}
