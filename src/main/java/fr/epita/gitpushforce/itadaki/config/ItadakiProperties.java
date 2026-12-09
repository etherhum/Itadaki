package fr.epita.gitpushforce.itadaki.config;

import java.net.URI;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.core.io.Resource;
import org.springframework.validation.annotation.Validated;

/**
 * Configuration applicative typée, préfixe {@code itadaki.*} (voir application.properties).
 */
@Validated
@ConfigurationProperties(prefix = "itadaki")
public record ItadakiProperties(
        @Valid @NotNull Storage storage,
        @Valid @NotNull OpenFoodFacts off) {

    /** Stockage objet compatible S3 (RustFS). */
    public record Storage(
            @NotNull URI endpoint,
            @NotBlank String region,
            @NotBlank String bucket,
            @NotBlank String accessKey,
            @NotBlank String secretKey) {
    }

    /** Open Food Facts : extrait importé dans H2 au démarrage + API (vignettes). */
    public record OpenFoodFacts(
            boolean importEnabled,
            Resource dataset,
            @NotNull URI apiBaseUrl,
            @NotBlank String userAgent) {
    }
}
