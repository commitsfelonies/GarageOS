package com.garageos.documents.internal;

import com.garageos.documents.DocumentType;
import com.garageos.shared.security.SecurityUtils;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/vehicles/{vehicleId}/documents")
class DocumentController {

    private final DocumentService documentService;

    DocumentController(DocumentService documentService) {
        this.documentService = documentService;
    }

    @GetMapping
    @PreAuthorize("@vehicleGuard.canAccess(#vehicleId, 'READ')")
    List<DocumentService.DocumentResponse> listDocuments(
        @PathVariable UUID vehicleId,
        @RequestParam(required = false) DocumentType docType
    ) {
        return documentService.listVehicleDocuments(vehicleId, docType);
    }

    @PostMapping("/upload-url")
    @PreAuthorize("@vehicleGuard.canAccess(#vehicleId, 'WRITE')")
    ResponseEntity<DocumentService.UploadUrlResponse> requestUploadUrl(
        @PathVariable UUID vehicleId,
        @Valid @RequestBody UploadUrlRequest request
    ) {
        DocumentService.UploadUrlResponse response = documentService.initiateUpload(
            SecurityUtils.requireCurrentUserId(),
            vehicleId,
            request.docType(),
            request.originalFilename(),
            request.mimeType(),
            request.sizeBytes(),
            request.expiryDate(),
            request.notes()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PatchMapping("/{documentId}")
    @PreAuthorize("@vehicleGuard.canAccess(#vehicleId, 'WRITE')")
    DocumentService.DocumentResponse updateDocumentMetadata(
        @PathVariable UUID vehicleId,
        @PathVariable UUID documentId,
        @Valid @RequestBody UpdateMetadataRequest request
    ) {
        return documentService.updateDocumentMetadata(
            SecurityUtils.requireCurrentUserId(),
            vehicleId,
            documentId,
            request.expiryDate(),
            request.notes()
        );
    }

    @PostMapping("/{documentId}/confirm")
    @PreAuthorize("@vehicleGuard.canAccess(#vehicleId, 'WRITE')")
    DocumentService.DocumentResponse confirmUpload(
        @PathVariable UUID vehicleId,
        @PathVariable UUID documentId,
        @RequestBody(required = false) ConfirmUploadRequest request
    ) {
        String checksum = request != null ? request.sha256Checksum() : null;
        boolean setAsPrimary = request != null && Boolean.TRUE.equals(request.setAsPrimary());
        return documentService.confirmUpload(vehicleId, documentId, checksum, setAsPrimary);
    }

    @GetMapping("/{documentId}/download-url")
    @PreAuthorize("@vehicleGuard.canAccess(#vehicleId, 'READ')")
    DocumentService.DownloadUrlResponse downloadUrl(
        @PathVariable UUID vehicleId,
        @PathVariable UUID documentId
    ) {
        return documentService.createDownloadUrl(vehicleId, documentId);
    }

    @DeleteMapping("/{documentId}")
    @PreAuthorize("@vehicleGuard.canAccess(#vehicleId, 'WRITE')")
    ResponseEntity<Void> deleteDocument(
        @PathVariable UUID vehicleId,
        @PathVariable UUID documentId
    ) {
        documentService.deleteDocument(SecurityUtils.requireCurrentUserId(), vehicleId, documentId);
        return ResponseEntity.noContent().build();
    }

    record UploadUrlRequest(
        @NotNull DocumentType docType,
        @NotBlank @Size(max = 255) String originalFilename,
        @NotBlank @Size(max = 100) String mimeType,
        @Min(1) long sizeBytes,
        LocalDate expiryDate,
        @Size(max = 500) String notes
    ) {
    }

    record UpdateMetadataRequest(
        LocalDate expiryDate,
        @Size(max = 500) String notes
    ) {
    }

    record ConfirmUploadRequest(
        @Size(max = 64) String sha256Checksum,
        Boolean setAsPrimary
    ) {
    }
}
