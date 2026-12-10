package fr.epita.gitpushforce.itadaki.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;

/** Métadonnées de la documentation Swagger (servie sur /swagger-ui.html). */
@Configuration(proxyBeanMethods = false)
public class OpenApiConfig {

    @Bean
    OpenAPI itadakiOpenApi() {
        return new OpenAPI().info(new Info()
                .title("Itadaki API")
                .version("0.0.1")
                .description("""
                        POC EPITA (cours Spring AI) : analyse nutritionnelle d'un plat à partir d'une photo \
                        (Spring AI + Ollama), correction itérative « ce n'est pas ça, c'est … », \
                        historique et suivi de consommation. Référentiel nutritionnel : Open Food Facts.""")
                .license(new License().name("Données Open Food Facts : ODbL")
                        .url("https://opendatacommons.org/licenses/odbl/1-0/")));
    }
}
