package com.smartteach.common.storage;

import com.smartteach.common.config.CorsProperties;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Optional;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.http.ContentDisposition;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.checksums.RequestChecksumCalculation;
import software.amazon.awssdk.core.checksums.ResponseChecksumValidation;
import software.amazon.awssdk.http.urlconnection.UrlConnectionHttpClient;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.model.CORSRule;
import software.amazon.awssdk.services.s3.model.NoSuchBucketException;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

/**
 * Private bucket reached through the S3 API. The browser uploads and downloads with short-lived
 * presigned URLs, so file bytes never pass through this server (Render's free plan has 512 MB RAM)
 * and the bucket itself is never public.
 */
@Slf4j
@Component
public class FileStorage {

    private final StorageProperties properties;
    private final CorsProperties cors;
    private final S3Client client;
    private final S3Presigner presigner;

    public FileStorage(StorageProperties properties, CorsProperties cors) {
        this.properties = properties;
        this.cors = cors;
        if (!properties.enabled()) {
            client = null;
            presigner = null;
            return;
        }
        URI endpoint = URI.create(properties.endpoint());
        Region region = Region.of(properties.region());
        StaticCredentialsProvider credentials = StaticCredentialsProvider.create(
                AwsBasicCredentials.create(properties.accessKey(), properties.secretKey()));
        client = S3Client.builder()
                .endpointOverride(endpoint)
                .region(region)
                .credentialsProvider(credentials)
                .forcePathStyle(true)
                .httpClientBuilder(UrlConnectionHttpClient.builder())
                // Newer SDKs add CRC checksums to every request; not every S3-compatible store accepts them.
                .requestChecksumCalculation(RequestChecksumCalculation.WHEN_REQUIRED)
                .responseChecksumValidation(ResponseChecksumValidation.WHEN_REQUIRED)
                .build();
        presigner = S3Presigner.builder()
                .endpointOverride(endpoint)
                .region(region)
                .credentialsProvider(credentials)
                .serviceConfiguration(S3Configuration.builder().pathStyleAccessEnabled(true).build())
                .build();
    }

    public boolean enabled() {
        return client != null;
    }

    /** URL for one PUT of exactly this type and size; the browser must send the same headers. */
    public String presignUpload(String key, String contentType, long size, Duration validFor) {
        return presigner.presignPutObject(request -> request
                .signatureDuration(validFor)
                .putObjectRequest(put -> put.bucket(properties.bucket()).key(key)
                        .contentType(contentType).contentLength(size)))
                .url().toString();
    }

    /** URL that downloads the object under its original name instead of opening it in the browser. */
    public String presignDownload(String key, String fileName, Duration validFor) {
        String disposition = ContentDisposition.attachment().filename(fileName, StandardCharsets.UTF_8).build()
                .toString();
        return presigner.presignGetObject(request -> request
                .signatureDuration(validFor)
                .getObjectRequest(get -> get.bucket(properties.bucket()).key(key)
                        .responseContentDisposition(disposition)))
                .url().toString();
    }

    /** Size in bytes, or empty when nothing was uploaded under this key. */
    public Optional<Long> size(String key) {
        try {
            return Optional.of(client.headObject(head -> head.bucket(properties.bucket()).key(key)).contentLength());
        } catch (NoSuchKeyException e) {
            return Optional.empty();
        }
    }

    /** The first bytes only (a range request), enough to recognise the file type. */
    public byte[] readStart(String key, int length) {
        return client.getObjectAsBytes(get -> get.bucket(properties.bucket()).key(key)
                .range("bytes=0-" + (length - 1))).asByteArray();
    }

    /** Deleting a key that does not exist is not an error in S3. */
    public void delete(String key) {
        client.deleteObject(delete -> delete.bucket(properties.bucket()).key(key));
    }

    /** Local development: RustFS starts empty, while an R2 bucket is set up in the Cloudflare dashboard. */
    @EventListener(ApplicationReadyEvent.class)
    public void createBucketIfAsked() {
        if (!enabled() || !properties.createBucket()) {
            return;
        }
        try {
            client.headBucket(head -> head.bucket(properties.bucket()));
        } catch (NoSuchBucketException e) {
            client.createBucket(create -> create.bucket(properties.bucket()));
            log.info("Created bucket {}", properties.bucket());
        }
        // The browser PUTs straight to the bucket, so the bucket must allow the frontend origin.
        client.putBucketCors(put -> put.bucket(properties.bucket()).corsConfiguration(config -> config.corsRules(
                CORSRule.builder()
                        .allowedOrigins(cors.allowedOrigins())
                        .allowedMethods("PUT", "GET")
                        .allowedHeaders("*")
                        .maxAgeSeconds(3600)
                        .build())));
    }
}
