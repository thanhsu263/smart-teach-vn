package com.smartteach.common.storage;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * An S3-compatible bucket: Cloudflare R2 in production, RustFS from docker-compose locally.
 * A blank bucket switches file uploads off; everything else keeps working.
 *
 * @param createBucket local development only: create the bucket and its CORS rules at startup
 */
@ConfigurationProperties("app.storage")
public record StorageProperties(String endpoint, String region, String bucket, String accessKey, String secretKey,
        boolean createBucket) {

    public boolean enabled() {
        return bucket != null && !bucket.isBlank();
    }
}
