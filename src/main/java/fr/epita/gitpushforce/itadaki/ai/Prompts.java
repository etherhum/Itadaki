package fr.epita.gitpushforce.itadaki.ai;

import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;

/**
 * Les prompts sont des fichiers {@code src/main/resources/prompts/*.st} (StringTemplate) :
 * on les modifie sans toucher au code, et les variables {@code {nom}} sont remplies par {@code .param(...)}.
 */
public final class Prompts {

    private Prompts() {
    }

    public static Resource get(String name) {
        return new ClassPathResource("prompts/" + name + ".st");
    }
}
