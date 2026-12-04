package com.garageos.documents.internal;

import com.garageos.documents.DocumentAccessApi;
import com.garageos.documents.DocumentType;
import com.garageos.garage.VehicleAccessApi;
import com.garageos.shared.audit.AuditService;
import com.garageos.shared.web.DomainException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
class DocumentService implements DocumentAccessApi {

    private static final long MAX_FILE_SIZE_BYTES = 10L * 1024L * 1024L;
    private static final Set<String> ALLOWED_MIME_TYPES = Set.of(
        "image/jpeg",
        "image/png",
        "image/webp",
        "application/pdf"
    );

    private final VehicleDocumentRepository documentRepository;
    private final VehicleAccessApi vehicleAccessApi;
    private final ObjectStoragePort objectStoragePort;
    private final AuditService auditService;

    DocumentService(
        VehicleDocumentRepository documentRepository,
        VehicleAccessApi vehicleAccessApi,
        ObjectStoragePort objectStoragePort,
        AuditService auditService
    ) {
        this.documentRepository = documentRepository;
        this.vehicleAccessApi = vehicleAccessApi;
        this.objectStoragePort = objectStoragePort;
        this.auditService = auditService;
    }

    @Override
    public boolean isActiveDocumentForVehicle(UUID vehicleId, UUID documentId) {
        return documentRepository.findByIdAndVehicleId(documentId, vehicleId)
            .map(d -> "ACTIVE".equals(d.getUploadStatus()))
            .orElse(false);
    }

    List<DocumentResponse> listVehicleDocuments(UUID vehicleId, DocumentType docType) {
        List<VehicleDocumentEntity> docs = docType != null
            ? documentRepository.findAllByVehicleIdAndDocTypeAndUploadStatusOrderByUploadedAtDesc(vehicleId, docType, "ACTIVE")
            : documentRepository.findAllByVehicleIdAndUploadStatusOrderByUploadedAtDesc(vehicleId, "ACTIVE");
        return docs.stream().map(DocumentResponse::from).toList();
    }

    @Transactional
    UploadUrlResponse initiateUpload(
        UUID userId,
        UUID vehicleId,
        DocumentType docType,
        String originalFilename,
        String mimeType,
        long sizeBytes
    ) {
        return initiateUpload(userId, vehicleId, docType, originalFilename, mimeType, sizeBytes, null, null);
    }

    @Transactional
    UploadUrlResponse initiateUpload(
        UUID userId,
        UUID vehicleId,
        DocumentType docType,
        String originalFilename,
        String mimeType,
        long sizeBytes,
        LocalDate expiryDate,
        String notes
    ) {
        if (!ALLOWED_MIME_TYPES.contains(mimeType)) {
            throw DomainException.badRequest("Unsupported file type. Allowed: JPEG, PNG, WebP, PDF");
        }
        if (sizeBytes <= 0 || sizeBytes > MAX_FILE_SIZE_BYTES) {
            throw DomainException.badRequest("File size must be between 1 byte and 10 MB");
        }
        if (docType == DocumentType.VEHICLE_PHOTO && "application/pdf".equals(mimeType)) {
            throw DomainException.badRequest("Vehicle photos must be JPEG, PNG, or WebP images");
        }

        UUID accountId = vehicleAccessApi.findAccountIdForVehicle(vehicleId)
            .orElseThrow(() -> DomainException.notFound("Vehicle not found"));

        String sanitizedName = sanitizeFilename(originalFilename);
        String storageKey = String.format("accounts/%s/vehicles/%s/%s-%s", accountId, vehicleId, UUID.randomUUID(), sanitizedName);

        VehicleDocumentEntity saved = documentRepository.save(new VehicleDocumentEntity(
            accountId,
            vehicleId,
            docType,
            storageKey,
            sanitizedName,
            mimeType,
            sizeBytes,
            userId,
            expiryDate,
            notes
        ));

        String uploadUrl = objectStoragePort.createPresignedPutUrl(
            storageKey,
            mimeType,
            sizeBytes,
            Duration.ofMinutes(5)
        );

        return new UploadUrlResponse(saved.getId(), storageKey, uploadUrl);
    }

    @Transactional
    DocumentResponse confirmUpload(UUID vehicleId, UUID documentId, String sha256Checksum, boolean setAsPrimary) {
        VehicleDocumentEntity doc = documentRepository.findByIdAndVehicleId(documentId, vehicleId)
            .orElseThrow(() -> DomainException.notFound("Document not found"));

        if (!"PENDING".equals(doc.getUploadStatus())) {
            throw DomainException.conflict("Document upload is already finalized or deleted");
        }

        ObjectStoragePort.StoredObjectMetadata metadata = objectStoragePort.headObject(doc.getStorageKey())
            .orElseThrow(() -> DomainException.badRequest("Uploaded file not found in object storage"));

        if (metadata.contentLength() <= 0 || metadata.contentLength() > MAX_FILE_SIZE_BYTES) {
            throw DomainException.badRequest("Uploaded object size exceeds policy");
        }

        doc.markActive(sha256Checksum);
        VehicleDocumentEntity saved = documentRepository.save(doc);

        if (setAsPrimary && saved.getDocType() == DocumentType.VEHICLE_PHOTO) {
            vehicleAccessApi.attachPrimaryPhoto(vehicleId, saved.getId());
        }

        if (auditService != null) {
            auditService.record(
                saved.getAccountId(),
                saved.getUploadedByUserId(),
                "VEHICLE_DOCUMENT",
                saved.getId(),
                "DOCUMENT_UPLOADED",
                "{\"docType\":\"" + saved.getDocType().name() + "\"}"
            );
        }

        return DocumentResponse.from(saved);
    }

    @Transactional
    DocumentResponse updateDocumentMetadata(
        UUID actorUserId,
        UUID vehicleId,
        UUID documentId,
        LocalDate expiryDate,
        String notes
    ) {
        VehicleDocumentEntity doc = documentRepository.findByIdAndVehicleId(documentId, vehicleId)
            .filter(d -> "ACTIVE".equals(d.getUploadStatus()))
            .orElseThrow(() -> DomainException.notFound("Active document not found"));

        doc.updateMetadata(expiryDate, notes);
        VehicleDocumentEntity saved = documentRepository.save(doc);
        if (auditService != null) {
            auditService.record(
                saved.getAccountId(),
                actorUserId,
                "VEHICLE_DOCUMENT",
                saved.getId(),
                "DOCUMENT_UPDATED",
                null
            );
        }
        return DocumentResponse.from(saved);
    }

    DownloadUrlResponse createDownloadUrl(UUID vehicleId, UUID documentId) {
        VehicleDocumentEntity doc = documentRepository.findByIdAndVehicleId(documentId, vehicleId)
            .filter(d -> "ACTIVE".equals(d.getUploadStatus()))
            .orElseThrow(() -> DomainException.notFound("Active document not found"));

        String url = objectStoragePort.createPresignedGetUrl(doc.getStorageKey(), Duration.ofSeconds(120));
        return new DownloadUrlResponse(doc.getId(), url, 120);
    }

    @Transactional
    void deleteDocument(UUID vehicleId, UUID documentId) {
        deleteDocument(null, vehicleId, documentId);
    }

    @Transactional
    void deleteDocument(UUID actorUserId, UUID vehicleId, UUID documentId) {
        VehicleDocumentEntity doc = documentRepository.findByIdAndVehicleId(documentId, vehicleId)
            .orElseThrow(() -> DomainException.notFound("Document not found"));

        doc.markDeleted();
        documentRepository.save(doc);
        objectStoragePort.deleteObject(doc.getStorageKey());
        if (auditService != null) {
            auditService.record(
                doc.getAccountId(),
                actorUserId,
                "VEHICLE_DOCUMENT",
                doc.getId(),
                "DOCUMENT_DELETED",
                "{\"docType\":\"" + doc.getDocType().name() + "\"}"
            );
        }
    }

    private static String sanitizeFilename(String filename) {
        String cleaned = filename.replaceAll("[^a-zA-Z0-9._-]", "_");
        return cleaned.length() > 120 ? cleaned.substring(0, 120) : cleaned;
    }

    record UploadUrlResponse(UUID documentId, String storageKey, String uploadUrl) {
    }

    record DownloadUrlResponse(UUID documentId, String downloadUrl, int expiresInSeconds) {
    }

    record DocumentResponse(
        UUID id,
        UUID vehicleId,
        DocumentType docType,
        String originalFilename,
        String mimeType,
        long sizeBytes,
        String verificationStatus,
        LocalDate expiryDate,
        String notes,
        Instant uploadedAt
    ) {
        static DocumentResponse from(VehicleDocumentEntity entity) {
            return new DocumentResponse(
                entity.getId(),
                entity.getVehicleId(),
                entity.getDocType(),
                entity.getOriginalFilename(),
                entity.getMimeType(),
                entity.getSizeBytes(),
                entity.getVerificationStatus(),
                entity.getExpiryDate(),
                entity.getNotes(),
                entity.getUploadedAt()
            );
        }
    }
}
