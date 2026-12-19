package com.heroweight.media.storage;

import com.heroweight.media.config.MediaProperties;
import java.net.URI;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.checksums.RequestChecksumCalculation;
import software.amazon.awssdk.core.checksums.ResponseChecksumValidation;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

/**
 * The clients for the object store. The same settings work for Cloudflare R2 and for the S3Mock of
 * local development: the bucket is part of the path, the region is R2's "auto", and the checksums
 * the SDK would add by default since 2.30 are left out, because only AWS itself expects them.
 */
@Configuration
class StorageConfig {

    private static final Region REGION = Region.of("auto");

    @Bean(destroyMethod = "close")
    S3Client s3Client(MediaProperties properties) {
        return S3Client.builder()
                .endpointOverride(URI.create(properties.storage().endpoint()))
                .region(REGION)
                .credentialsProvider(credentials(properties))
                .serviceConfiguration(S3Configuration.builder()
                        .pathStyleAccessEnabled(true)
                        // R2 refuses the chunked signing the SDK would use for uploads.
                        .chunkedEncodingEnabled(false)
                        .build())
                .requestChecksumCalculation(RequestChecksumCalculation.WHEN_REQUIRED)
                .responseChecksumValidation(ResponseChecksumValidation.WHEN_REQUIRED)
                .build();
    }

    /** Signs addresses for the endpoint phones and browsers use, which need not be the backend's own. */
    @Bean(destroyMethod = "close")
    S3Presigner s3Presigner(MediaProperties properties) {
        return S3Presigner.builder()
                .endpointOverride(URI.create(properties.storage().publicEndpoint()))
                .region(REGION)
                .credentialsProvider(credentials(properties))
                .serviceConfiguration(
                        S3Configuration.builder().pathStyleAccessEnabled(true).build())
                .build();
    }

    private static StaticCredentialsProvider credentials(MediaProperties properties) {
        return StaticCredentialsProvider.create(AwsBasicCredentials.create(
                properties.storage().accessKey(), properties.storage().secretKey()));
    }
}
