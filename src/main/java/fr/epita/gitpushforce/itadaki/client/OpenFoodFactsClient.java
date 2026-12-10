package fr.epita.gitpushforce.itadaki.client;

import java.time.Duration;
import java.util.Optional;

import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import fr.epita.gitpushforce.itadaki.config.ItadakiProperties;

import tools.jackson.databind.JsonNode;

/**
 * API en ligne d'Open Food Facts, utilisée uniquement pour les vignettes des produits
 * (l'extrait importé en base ne contient pas toujours l'adresse de la photo). Lecture anonyme, sans compte.
 */
@Component
public class OpenFoodFactsClient {

    private final RestClient client;

    public OpenFoodFactsClient(RestClient.Builder builder, ItadakiProperties properties) {
        var off = properties.off();
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(3)); // timeouts courts : une vignette ne doit pas bloquer la page
        factory.setReadTimeout(Duration.ofSeconds(8));
        this.client = builder.clone()
                .baseUrl(off.apiBaseUrl().toString())
                .requestFactory(factory)
                .defaultHeader("User-Agent", off.userAgent()) // demandé par Open Food Facts
                .build();
    }

    /** Adresse de la vignette d'un produit (vide si le produit n'a pas de photo). */
    public Optional<String> imageUrl(String code) {
        JsonNode body = client.get()
                .uri(u -> u.path("/api/v2/product/{code}.json").queryParam("fields", "image_front_small_url").build(code))
                .retrieve()
                .onStatus(s -> s.value() == 404, (req, res) -> { }) // produit inconnu : pas une erreur
                .body(JsonNode.class);
        String url = body == null ? null : text(body.path("product"), "image_front_small_url");
        return Optional.ofNullable(url);
    }

    private static String text(JsonNode node, String field) {
        JsonNode v = node.get(field);
        if (v == null || v.isNull() || v.asString().isBlank()) {
            return null;
        }
        return v.asString().strip();
    }
}
