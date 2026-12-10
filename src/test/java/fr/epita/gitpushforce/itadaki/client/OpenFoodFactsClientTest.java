package fr.epita.gitpushforce.itadaki.client;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;

import com.sun.net.httpserver.HttpServer;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;

import fr.epita.gitpushforce.itadaki.config.ItadakiProperties;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Le client impose sa propre fabrique de requêtes (timeouts courts) : on le teste contre un vrai petit
 * serveur HTTP local plutôt qu'avec MockRestServiceServer.
 */
class OpenFoodFactsClientTest {

    private HttpServer server;
    private final AtomicReference<String> lastUri = new AtomicReference<>();
    private final AtomicReference<String> lastUserAgent = new AtomicReference<>();
    private final AtomicReference<Integer> status = new AtomicReference<>(200);
    private final AtomicReference<String> body = new AtomicReference<>("{}");

    @BeforeEach
    void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            lastUri.set(exchange.getRequestURI().toString());
            lastUserAgent.set(exchange.getRequestHeaders().getFirst("User-Agent"));
            byte[] bytes = body.get().getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(status.get(), bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        server.start();
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    private OpenFoodFactsClient client() {
        var props = new ItadakiProperties(
                new ItadakiProperties.Storage(URI.create("http://localhost:9100"), "us-east-1", "b", "k", "s"),
                new ItadakiProperties.OpenFoodFacts(false, null,
                        URI.create("http://127.0.0.1:" + server.getAddress().getPort()), "Itadaki-test/1.0"));
        return new OpenFoodFactsClient(RestClient.builder(), props);
    }

    @Test
    void returnsTheThumbnailOfAProduct() {
        body.set("{\"product\":{\"image_front_small_url\":\" https://img.test/skyr.jpg \"}}");

        assertThat(client().imageUrl("3033")).contains("https://img.test/skyr.jpg");

        assertThat(lastUri.get()).isEqualTo("/api/v2/product/3033.json?fields=image_front_small_url");
        assertThat(lastUserAgent.get()).isEqualTo("Itadaki-test/1.0"); // demandé par Open Food Facts
    }

    @Test
    void productWithoutPictureGivesNothing() {
        body.set("{\"product\":{}}");
        assertThat(client().imageUrl("1")).isEmpty();
    }

    @Test
    void blankOrNullPictureFieldGivesNothing() {
        var client = client();

        body.set("{\"product\":{\"image_front_small_url\":\"  \"}}");
        assertThat(client.imageUrl("2")).isEmpty();

        body.set("{\"product\":{\"image_front_small_url\":null}}");
        assertThat(client.imageUrl("3")).isEmpty();
    }

    @Test
    void unknownProductIsNotAnError() {
        status.set(404);
        body.set("{\"status\":0}");
        assertThat(client().imageUrl("999")).isEmpty();
    }
}
