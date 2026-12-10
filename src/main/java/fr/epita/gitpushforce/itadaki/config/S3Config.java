package fr.epita.gitpushforce.itadaki.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Configuration;

/** Client AWS S3 pointé sur RustFS au lieu d'Amazon. */
@Configuration(proxyBeanMethods = false)
public class S3Config {

    @Bean(destroyMethod = "close")
    S3Client s3Client(ItadakiProperties properties) {
        var storage = properties.storage();
        return S3Client.builder()
                .endpointOverride(storage.endpoint()) // http://localhost:9100 (docker-compose)
                .region(Region.of(storage.region()))
                .credentialsProvider(StaticCredentialsProvider.create(
                        AwsBasicCredentials.create(storage.accessKey(), storage.secretKey())))
                // RustFS attend des URL http://hôte/bucket/clé, pas http://bucket.hôte/clé comme Amazon
                .serviceConfiguration(S3Configuration.builder().pathStyleAccessEnabled(true).build())
                .build();
    }
}
