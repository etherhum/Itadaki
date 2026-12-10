package fr.epita.gitpushforce.itadaki.ai.output;

import java.util.List;

import org.junit.jupiter.api.Test;

import fr.epita.gitpushforce.itadaki.ai.output.CorrectionIntent.PortionChange;
import fr.epita.gitpushforce.itadaki.ai.output.CorrectionIntent.Replacement;

import static org.assertj.core.api.Assertions.assertThat;

class CorrectionIntentTest {

    @Test
    void nullListsFromTheModelBecomeEmptyLists() {
        var intent = new CorrectionIntent("ok", null, null, null, null, null, null);
        assertThat(intent.replacements()).isEmpty();
        assertThat(intent.added()).isEmpty();
        assertThat(intent.removed()).isEmpty();
        assertThat(intent.portions()).isEmpty();
        assertThat(intent.asConstraints()).isEmpty();
    }

    @Test
    void everyKindOfCorrectionBecomesAConstraintLine() {
        var intent = new CorrectionIntent("Compris", "Kebab", List.of(new Replacement("burger", "kebab")),
                List.of("oignon"), List.of("fromage"), List.of(new PortionChange("frites", 150, null)),
                "sauce blanche");

        assertThat(intent.asConstraints()).containsExactly(
                "Le plat est : Kebab",
                "Ce n'est pas « burger » mais « kebab »",
                "L'assiette contient aussi : oignon",
                "L'assiette ne contient PAS : fromage",
                "Quantité de frites : 150 g",
                "sauce blanche");
    }

    @Test
    void blankDishNameAndInstructionsAreIgnored() {
        var intent = new CorrectionIntent("", "  ", List.of(), List.of(), List.of(), List.of(), " ");
        assertThat(intent.asConstraints()).isEmpty();
    }

    @Test
    void portionWithoutGramsKeepsTheNaturalLanguageDescription() {
        var intent = new CorrectionIntent("", "", List.of(), List.of(), List.of(),
                List.of(new PortionChange("riz", 0, "deux fois plus")), "");
        assertThat(intent.asConstraints()).singleElement().asString().contains("riz").contains("deux fois plus")
                .doesNotContain(" g");
    }
}
