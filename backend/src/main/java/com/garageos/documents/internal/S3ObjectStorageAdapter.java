package com.garageos.documents.internal;

import com.garageos.shared.config.GarageOsProperties;
import jakarta.annotation.PreDestroy;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.model.CreateBucketRequest;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadBucketRequest;
import software.amazon.awssdk.services.s3.model.HeadObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadObjectResponse;
import software.amazon.awssdk.services.s3.model.NoSuchBucketException;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.S3Exception;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;
import software.amazon.awssdk.services.s3.presigner.model.PutObjectPresignRequest;

import java.net.URI;
import java.time.Duration;
import java.util.Optional;

@Component
class S3ObjectStorageAdapter implements ObjectStoragePort {

    private final String bucket;
    private final S3Client s3Client;
    private final S3Presigner s3Presigner;
    private volatile boolean bucketVerified = false;

    S3ObjectStorageAdapter(GarageOsProperties properties) {
        GarageOsProperties.Storage storage = properties.getStorage();
        this.bucket = storage.getBucket();

        StaticCredentialsProvider credentials = StaticCredentialsProvider.create(
            AwsBasicCredentials.create(storage.getAccessKey(), storage.getSecretKey())
        );
        Region region = Region.of(storage.getRegion());
        S3Configuration s3Config = S3Configuration.builder()
            .pathStyleAccessEnabled(true)
            .build();

        this.s3Client = S3Client.builder()
            .endpointOverride(URI.create(storage.getEndpoint()))
            .credentialsProvider(credentials)
            .region(region)
            .serviceConfiguration(s3Config)
            .build();

        String presignEndpoint = storage.getPublicEndpoint() != null && !storage.getPublicEndpoint().isBlank()
            ? storage.getPublicEndpoint()
            : storage.getEndpoint();

        this.s3Presigner = S3Presigner.builder()
            .endpointOverride(URI.create(presignEndpoint))
            .credentialsProvider(credentials)
            .region(region)
            .serviceConfiguration(s3Config)
            .build();
    }

    @Override
    public String createPresignedPutUrl(String storageKey, String contentType, long sizeBytes, Duration ttl) {
        ensureBucketExists();
        PutObjectRequest putRequest = PutObjectRequest.builder()
            .bucket(bucket)
            .key(storageKey)
            .contentType(contentType)
            .contentLength(sizeBytes)
            .build();

        PutObjectPresignRequest presignRequest = PutObjectPresignRequest.builder()
            .signatureDuration(ttl)
            .putObjectRequest(putRequest)
            .build();

        return s3Presigner.presignPutObject(presignRequest).url().toString();
    }

    @Override
    public String createPresignedGetUrl(String storageKey, Duration ttl) {
        GetObjectRequest getRequest = GetObjectRequest.builder()
            .bucket(bucket)
            .key(storageKey)
            .build();

        GetObjectPresignRequest presignRequest = GetObjectPresignRequest.builder()
            .signatureDuration(ttl)
            .getObjectRequest(getRequest)
            .build();

        return s3Presigner.presignGetObject(presignRequest).url().toString();
    }

    @Override
    public Optional<StoredObjectMetadata> headObject(String storageKey) {
        try {
            HeadObjectResponse response = s3Client.headObject(
                HeadObjectRequest.builder().bucket(bucket).key(storageKey).build()
            );
            return Optional.of(new StoredObjectMetadata(response.contentLength(), response.contentType()));
        } catch (NoSuchKeyException ex) {
            return Optional.empty();
        }
    }

    @Override
    public void deleteObject(String storageKey) {
        s3Client.deleteObject(DeleteObjectRequest.builder().bucket(bucket).key(storageKey).build());
    }

    private void ensureBucketExists() {
        if (bucketVerified) {
            return;
        }
        synchronized (this) {
            if (bucketVerified) {
                return;
            }
            try {
                s3Client.headBucket(HeadBucketRequest.builder().bucket(bucket).build());
            } catch (NoSuchBucketException ex) {
                s3Client.createBucket(CreateBucketRequest.builder().bucket(bucket).build());
            } catch (S3Exception ex) {
                if (ex.statusCode() == 404) {
                    s3Client.createBucket(CreateBucketRequest.builder().bucket(bucket).build());
                } else {
                    throw ex;
                }
            }
            bucketVerified = true;
        }
    }

    @PreDestroy
    void close() {
        s3Presigner.close();
        s3Client.close();
    }
}
