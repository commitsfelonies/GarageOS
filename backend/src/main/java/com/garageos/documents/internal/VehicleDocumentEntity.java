package com.garageos.documents.internal;

import com.garageos.documents.DocumentType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "vehicle_documents")
class VehicleDocumentEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "account_id", nullable = false)
    private UUID accountId;

    @Column(name = "vehicle_id", nullable = false)
    private UUID vehicleId;

    @Enumerated(EnumType.STRING)
    @Column(name = "doc_type", nullable = false, length = 40)
    private DocumentType docType;

    @Column(name = "storage_key", nullable = false, unique = true, length = 512)
    private String storageKey;

    @Column(name = "original_filename", nullable = false, length = 255)
    private String originalFilename;

    @Column(name = "mime_type", nullable = false, length = 100)
    private String mimeType;

    @Column(name = "size_bytes", nullable = false)
    private long sizeBytes;

    @Column(name = "sha256_checksum", length = 64)
    private String sha256Checksum;

    @Column(name = "upload_status", nullable = false, length = 20)
    private String uploadStatus = "PENDING";

    @Column(name = "verification_status", nullable = false, length = 30)
    private String verificationStatus = "USER_ENTERED";

    @Column(name = "uploaded_by_user_id")
    private UUID uploadedByUserId;

    @Column(name = "uploaded_at", nullable = false)
    private Instant uploadedAt = Instant.now();

    @Column(name = "expiry_date")
    private LocalDate expiryDate;

    @Column(length = 500)
    private String notes;

    protected VehicleDocumentEntity() {
    }

    VehicleDocumentEntity(
        UUID accountId,
        UUID vehicleId,
        DocumentType docType,
        String storageKey,
        String originalFilename,
        String mimeType,
        long sizeBytes,
        UUID uploadedByUserId
    ) {
        this(accountId, vehicleId, docType, storageKey, originalFilename, mimeType, sizeBytes, uploadedByUserId, null, null);
    }

    VehicleDocumentEntity(
        UUID accountId,
        UUID vehicleId,
        DocumentType docType,
        String storageKey,
        String originalFilename,
        String mimeType,
        long sizeBytes,
        UUID uploadedByUserId,
        LocalDate expiryDate,
        String notes
    ) {
        this.accountId = accountId;
        this.vehicleId = vehicleId;
        this.docType = docType;
        this.storageKey = storageKey;
        this.originalFilename = originalFilename;
        this.mimeType = mimeType;
        this.sizeBytes = sizeBytes;
        this.uploadedByUserId = uploadedByUserId;
        this.expiryDate = expiryDate;
        this.notes = trimOrNull(notes);
    }

    void markActive(String sha256Checksum) {
        this.uploadStatus = "ACTIVE";
        this.sha256Checksum = sha256Checksum;
    }

    void updateMetadata(LocalDate expiryDate, String notes) {
        this.expiryDate = expiryDate;
        this.notes = trimOrNull(notes);
    }

    private static String trimOrNull(String val) {
        return val != null && !val.isBlank() ? val.trim() : null;
    }

    void markDeleted() {
        this.uploadStatus = "DELETED";
    }

    UUID getId() {
        return id;
    }

    UUID getAccountId() {
        return accountId;
    }

    UUID getVehicleId() {
        return vehicleId;
    }

    DocumentType getDocType() {
        return docType;
    }

    String getStorageKey() {
        return storageKey;
    }

    String getOriginalFilename() {
        return originalFilename;
    }

    String getMimeType() {
        return mimeType;
    }

    long getSizeBytes() {
        return sizeBytes;
    }

    String getSha256Checksum() {
        return sha256Checksum;
    }

    String getUploadStatus() {
        return uploadStatus;
    }

    String getVerificationStatus() {
        return verificationStatus;
    }

    UUID getUploadedByUserId() {
        return uploadedByUserId;
    }

    Instant getUploadedAt() {
        return uploadedAt;
    }

    LocalDate getExpiryDate() {
        return expiryDate;
    }

    String getNotes() {
        return notes;
    }
}
