package fr.epita.gitpushforce.itadaki.analysis;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import fr.epita.gitpushforce.itadaki.ai.output.CorrectionIntent;
import fr.epita.gitpushforce.itadaki.ai.output.CorrectionIntent.Replacement;
import fr.epita.gitpushforce.itadaki.ai.output.PlateRecognition;
import fr.epita.gitpushforce.itadaki.ai.output.PlateRecognition.RecognizedIngredient;
import org.junit.jupiter.api.Test;

class CorrectionGuardTest {

    private static PlateRecognition plate(String dish, String... ingredients) {
        var items = java.util.Arrays.stream(ingredients)
                .map(n -> new RecognizedIngredient(n, 100, 100, 5, 10, 5, 1, 0.8))
                .toList();
        return new PlateRecognition(true, dish, "", "", 0.8, items, List.of(), "");
    }

    private static CorrectionIntent replace(String from, String to) {
        return new CorrectionIntent("", "", List.of(new Replacement(from, to)), List.of(), List.of(), List.of(), "");
    }

    @Test
    void acceptsAnalysisThatAppliesTheReplacement() {
        var rec = plate("Bowl de quinoa au poulet", "quinoa cuit", "blanc de poulet");
        assertThat(CorrectionGuard.violations(rec, List.of(replace("riz blanc cuit", "quinoa")))).isEmpty();
    }

    @Test
    void flagsReplacementIgnoredByTheModel() {
        var rec = plate("Bowl de riz au poulet", "riz blanc cuit", "blanc de poulet");
        assertThat(CorrectionGuard.violations(rec, List.of(replace("riz blanc cuit", "quinoa"))))
                .anySatisfy(p -> assertThat(p).contains("quinoa"))
                .anySatisfy(p -> assertThat(p).contains("encore présent"));
    }

    @Test
    void earlierCorrectionsStayEnforced() {
        var first = replace("burger", "kebab");
        var second = new CorrectionIntent("", "", List.of(), List.of(), List.of("fromage"), List.of(), "");
        var rec = plate("Burger", "pain burger", "steak haché", "fromage fondu");
        var problems = CorrectionGuard.violations(rec, List.of(first, second));
        assertThat(problems).anySatisfy(p -> assertThat(p).contains("kebab"));
        assertThat(problems).anySatisfy(p -> assertThat(p).contains("fromage"));
    }

    @Test
    void addedIngredientMustAppear() {
        var intent = new CorrectionIntent("", "", List.of(), List.of("avocat"), List.of(), List.of(), "");
        assertThat(CorrectionGuard.violations(plate("Salade", "laitue"), List.of(intent))).hasSize(1);
        assertThat(CorrectionGuard.violations(plate("Salade", "laitue", "avocat"), List.of(intent))).isEmpty();
    }
}
