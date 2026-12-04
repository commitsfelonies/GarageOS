package com.garageos.documents.internal;

import com.garageos.documents.DocumentType;
import com.garageos.garage.VehicleAccessApi;
import com.garageos.shared.web.DomainException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DocumentServiceTest {

    @Mock
    private VehicleDocumentRepository documentRepository;

    @Mock
    private VehicleAccessApi vehicleAccessApi;

    @Mock
    private ObjectStoragePort objectStoragePort;

    @InjectMocks
    private DocumentService documentService;

    @Test
    void initiateUploadRejectsPdfAsVehiclePhotoAndOversizedFiles() {
        UUID userId = UUID.randomUUID();
        UUID vehicleId = UUID.randomUUID();

        assertThatThrownBy(() -> documentService.initiateUpload(
            userId, vehicleId, DocumentType.VEHICLE_PHOTO, "car.pdf", "application/pdf", 1024L
        ))
            .isInstanceOf(DomainException.class)
            .hasMessageContaining("Vehicle photos must be JPEG, PNG, or WebP");

        assertThatThrownBy(() -> documentService.initiateUpload(
            userId, vehicleId, DocumentType.VEHICLE_PHOTO, "huge.jpg", "image/jpeg", 20L * 1024L * 1024L
        ))
            .isInstanceOf(DomainException.class)
            .hasMessageContaining("10 MB");
    }

    @Test
    void confirmUploadMarksActiveAndAttachesPrimaryPhoto() {
        UUID userId = UUID.randomUUID();
        UUID accountId = UUID.randomUUID();
        UUID vehicleId = UUID.randomUUID();

        when(vehicleAccessApi.findAccountIdForVehicle(vehicleId)).thenReturn(Optional.of(accountId));
        when(documentRepository.save(any(VehicleDocumentEntity.class))).thenAnswer(inv -> inv.getArgument(0));
        when(objectStoragePort.createPresignedPutUrl(anyString(), eq("image/jpeg"), eq(2048L), any(Duration.class)))
            .thenReturn("https://minio.local/presigned-put");

        DocumentService.UploadUrlResponse upload = documentService.initiateUpload(
            userId, vehicleId, DocumentType.VEHICLE_PHOTO, "front view.jpg", "image/jpeg", 2048L
        );
        assertThat(upload.uploadUrl()).isEqualTo("https://minio.local/presigned-put");

        VehicleDocumentEntity pendingDoc = new VehicleDocumentEntity(
            accountId, vehicleId, DocumentType.VEHICLE_PHOTO, upload.storageKey(), "front_view.jpg", "image/jpeg", 2048L, userId
        );
        when(documentRepository.findByIdAndVehicleId(any(), eq(vehicleId))).thenReturn(Optional.of(pendingDoc));
        when(objectStoragePort.headObject(upload.storageKey()))
            .thenReturn(Optional.of(new ObjectStoragePort.StoredObjectMetadata(2048L, "image/jpeg")));

        DocumentService.DocumentResponse confirmed = documentService.confirmUpload(vehicleId, UUID.randomUUID(), "abc123", true);
        assertThat(confirmed.verificationStatus()).isEqualTo("USER_ENTERED");
        verify(vehicleAccessApi).attachPrimaryPhoto(eq(vehicleId), any());
    }
}
