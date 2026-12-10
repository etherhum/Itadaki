package fr.epita.gitpushforce.itadaki.exception;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class GlobalExceptionHandlerTest {

    @RestController
    static class Thrower {
        @GetMapping("/not-found")
        void notFound() {
            throw new NotFoundException("Repas", 42);
        }

        @GetMapping("/bad-request")
        void badRequest() {
            throw new IllegalArgumentException("Photo manquante");
        }

        @GetMapping("/not-food")
        void notFood() {
            throw new NotFoodException("un paysage");
        }

        @GetMapping("/ai-down")
        void aiDown() {
            throw new AiUnavailableException("Ollama injoignable", new RuntimeException("connection refused"));
        }

        @GetMapping("/too-large")
        void tooLarge() {
            throw new MaxUploadSizeExceededException(15L * 1024 * 1024);
        }
    }

    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new Thrower())
            .setControllerAdvice(new GlobalExceptionHandler()).build();

    @Test
    void notFoundIs404() throws Exception {
        mvc.perform(get("/not-found")).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title").value("Ressource introuvable"))
                .andExpect(jsonPath("$.detail").value("Repas introuvable : 42"));
    }

    @Test
    void illegalArgumentIs400() throws Exception {
        mvc.perform(get("/bad-request")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Photo manquante"));
    }

    @Test
    void photoWithoutFoodIs422() throws Exception {
        mvc.perform(get("/not-food")).andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.title").value("Pas de nourriture détectée"))
                .andExpect(jsonPath("$.detail").value("Aucun plat détecté sur la photo : un paysage"));
    }

    @Test
    void aiDownIs502() throws Exception {
        mvc.perform(get("/ai-down")).andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.title").value("Analyse IA impossible"));
    }

    @Test
    void oversizedPhotoIs413() throws Exception {
        mvc.perform(get("/too-large")).andExpect(status().isContentTooLarge())
                .andExpect(jsonPath("$.title").value("Photo trop volumineuse"));
    }
}
