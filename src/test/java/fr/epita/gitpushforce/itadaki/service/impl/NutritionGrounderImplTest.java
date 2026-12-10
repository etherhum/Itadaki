package fr.epita.gitpushforce.itadaki.service.impl;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.mockito.Answers;
import org.springframework.ai.chat.client.ChatClient;

import fr.epita.gitpushforce.itadaki.model.FoodReference;
import fr.epita.gitpushforce.itadaki.model.enums.FoodSource;
import fr.epita.gitpushforce.itadaki.service.FoodSearchService;
import fr.epita.gitpushforce.itadaki.service.NutritionGrounder.Match;
import fr.epita.gitpushforce.itadaki.support.FakeChatModel;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class NutritionGrounderImplTest {

    private static FoodReference ref(String code, String name, FoodSource source) {
        var f = new FoodReference();
        f.setCode(code);
        f.setName(name);
        f.setSource(source);
        return f;
    }

    // --- parsing de la réponse « ingrédient => code » ---

    @Test
    void parsesArrowLines() {
        var matches = NutritionGrounderImpl.parse("- riz blanc cuit => gen-riz-blanc\n- poulet rôti => gen-poulet");
        assertThat(matches).containsExactly(new Match("riz blanc cuit", "gen-riz-blanc"),
                new Match("poulet rôti", "gen-poulet"));
    }

    @Test
    void parsesOtherSeparatorsBulletsAndBackticks() {
        var matches = NutritionGrounderImpl.parse("* tomate -> `3017620422003`\n• salade : gen-salade");
        assertThat(matches).containsExactly(new Match("tomate", "3017620422003"), new Match("salade", "gen-salade"));
    }

    @Test
    void aucunMeansNoFood() {
        assertThat(NutritionGrounderImpl.parse("- sauce secrète => AUCUN"))
                .containsExactly(new Match("sauce secrète", ""));
        assertThat(NutritionGrounderImpl.parse("- sauce secrète => aucun"))
                .containsExactly(new Match("sauce secrète", ""));
    }

    @Test
    void stripsMarkdownBoldFromIngredientNames() {
        assertThat(NutritionGrounderImpl.parse("- **riz** => gen-riz")).containsExactly(new Match("riz", "gen-riz"));
    }

    @Test
    void ignoresChatterAndNull() {
        assertThat(NutritionGrounderImpl.parse("Voici mes choix :\n\nBonne journée !")).isEmpty();
        assertThat(NutritionGrounderImpl.parse(null)).isEmpty();
    }

    // --- ground() ---

    @Test
    void unchangedIngredientsReuseTheirReferenceWithoutCallingTheModel() {
        var chat = mock(ChatClient.class);
        var foods = mock(FoodSearchService.class);
        var rice = ref("gen-riz", "Riz blanc cuit", FoodSource.GENERIC);
        when(foods.findByCode("gen-riz")).thenReturn(Optional.of(rice));

        var result = new NutritionGrounderImpl(chat, foods)
                .ground("Bowl", List.of("riz blanc cuit"), Map.of("riz blanc cuit", "gen-riz"));

        assertThat(result.byIngredient()).containsEntry("riz blanc cuit", rice);
        verifyNoInteractions(chat);
    }

    @Test
    void fallsBackToGenericLocalSearchWhenTheModelIsUnavailable() {
        ChatClient chat = mock(ChatClient.class, Answers.RETURNS_DEEP_STUBS);
        when(chat.prompt()).thenThrow(new IllegalStateException("Ollama arrêté"));
        var foods = mock(FoodSearchService.class);
        var offProduct = ref("3017", "Riz sec", FoodSource.OFF_DUMP);
        var generic = ref("gen-riz", "Riz blanc cuit", FoodSource.GENERIC);
        when(foods.search(anyString(), anyInt())).thenReturn(List.of(offProduct, generic));

        var result = new NutritionGrounderImpl(chat, foods).ground("Bowl", List.of("riz"), Map.of());

        // le produit OFF est écarté : seules les références génériques servent de repli
        assertThat(result.byIngredient()).containsEntry("riz", generic);
    }

    @Test
    void ingredientWithoutAnyReferenceIsLeftOut() {
        ChatClient chat = mock(ChatClient.class, Answers.RETURNS_DEEP_STUBS);
        when(chat.prompt()).thenThrow(new IllegalStateException("Ollama arrêté"));
        var foods = mock(FoodSearchService.class);
        when(foods.search(anyString(), anyInt())).thenReturn(List.of());

        var result = new NutritionGrounderImpl(chat, foods).ground("Bowl", List.of("truc inconnu"), Map.of());

        assertThat(result.byIngredient()).isEmpty();
    }

    // --- ground() avec un vrai ChatClient branché sur un faux modèle ---

    private static NutritionGrounderImpl withModel(FakeChatModel model, FoodSearchService foods) {
        return new NutritionGrounderImpl(ChatClient.builder(model).build(), foods);
    }

    @Test
    void theModelChoicesAreResolvedAgainstTheDatabase() {
        var foods = mock(FoodSearchService.class);
        var rice = ref("gen-riz", "Riz blanc cuit", FoodSource.GENERIC);
        var chicken = ref("gen-poulet", "Poulet rôti", FoodSource.GENERIC);
        when(foods.findByCode("gen-riz")).thenReturn(Optional.of(rice));
        when(foods.findByCode("gen-poulet")).thenReturn(Optional.of(chicken));
        when(foods.findByCode("inventé")).thenReturn(Optional.empty());
        var model = FakeChatModel.replying("- riz blanc cuit => gen-riz\n- Poulet rôti => gen-poulet\n- sauce => inventé");

        var result = withModel(model, foods).ground("Bowl", List.of("riz blanc cuit", "poulet rôti", "sauce"), Map.of());

        assertThat(result.byIngredient()).containsEntry("riz blanc cuit", rice).containsEntry("poulet rôti", chicken)
                .doesNotContainKey("sauce"); // code inexistant en base : ignoré
        assertThat(result.stats().model()).isEqualTo(FakeChatModel.MODEL);
        assertThat(model.lastUserText()).contains("Bowl").contains("- riz blanc cuit").contains("- sauce");
    }

    @Test
    void onlyTheIngredientsWithoutAKnownReferenceAreSentToTheModel() {
        var foods = mock(FoodSearchService.class);
        var rice = ref("gen-riz", "Riz blanc cuit", FoodSource.GENERIC);
        var quinoa = ref("gen-quinoa", "Quinoa cuit", FoodSource.GENERIC);
        when(foods.findByCode("gen-riz")).thenReturn(Optional.of(rice));
        when(foods.findByCode("gen-quinoa")).thenReturn(Optional.of(quinoa));
        var model = FakeChatModel.replying("- quinoa cuit => gen-quinoa");

        var result = withModel(model, foods).ground("Bowl", List.of("riz blanc cuit", "quinoa cuit"),
                Map.of("riz blanc cuit", "gen-riz"));

        assertThat(result.byIngredient()).containsEntry("riz blanc cuit", rice).containsEntry("quinoa cuit", quinoa);
        assertThat(model.lastUserText()).contains("quinoa cuit").doesNotContain("- riz blanc cuit");
    }

    @Test
    void aSlightlyRewrittenIngredientNameIsStillMatched() {
        var foods = mock(FoodSearchService.class);
        var rice = ref("gen-riz", "Riz blanc cuit", FoodSource.GENERIC);
        when(foods.findByCode("gen-riz")).thenReturn(Optional.of(rice));
        var model = FakeChatModel.replying("- riz blanc => gen-riz"); // le modèle a raccourci le nom

        var result = withModel(model, foods).ground("Bowl", List.of("riz blanc cuit"), Map.of());

        assertThat(result.byIngredient()).containsEntry("riz blanc cuit", rice);
    }

    @Test
    void noneAnswerFallsBackOnTheLocalSearch() {
        var foods = mock(FoodSearchService.class);
        var generic = ref("gen-sauce", "Sauce blanche", FoodSource.GENERIC);
        when(foods.search(anyString(), anyInt())).thenReturn(List.of(generic));
        var model = FakeChatModel.replying("- sauce blanche => AUCUN");

        var result = withModel(model, foods).ground("Kebab", List.of("sauce blanche"), Map.of());

        assertThat(result.byIngredient()).containsEntry("sauce blanche", generic);
    }
}
