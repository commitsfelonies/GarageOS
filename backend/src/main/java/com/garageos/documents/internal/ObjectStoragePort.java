package com.garageos.documents.internal;

import java.time.Duration;
import java.util.Optional;

interface ObjectStoragePort {

    String createPresignedPutUrl(String storageKey, String contentType, long sizeBytes, Duration ttl);

    String createPresignedGetUrl(String storageKey, Duration ttl);

    Optional<StoredObjectMetadata> headObject(String storageKey);

    void deleteObject(String storageKey);

    record StoredObjectMetadata(long contentLength, String contentType) {
    }
}
