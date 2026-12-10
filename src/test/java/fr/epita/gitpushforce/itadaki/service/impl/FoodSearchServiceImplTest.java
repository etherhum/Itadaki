package fr.epita.gitpushforce.itadaki.service.impl;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Limit;

import fr.epita.gitpushforce.itadaki.client.OpenFoodFactsClient;
import fr.epita.gitpushforce.itadaki.model.FoodReference;
import fr.epita.gitpushforce.itadaki.model.enums.FoodSource;
import fr.epita.gitpushforce.itadaki.repository.FoodReferenceRepository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class FoodSearchServiceImplTest {

    private final FoodReferenceRepository repo = mock(FoodReferenceRepository.class);
    private final OpenFoodFactsClient api = mock(OpenFoodFactsClient.class);
    private final FoodSearchServiceImpl service = new FoodSearchServiceImpl(repo, api);

    private static FoodReference food(String code, String name, String brands, FoodSource source, int scans) {
        var f = new FoodReference();
        f.setCode(code);
        f.setName(name);
        f.setBrands(brands);
        f.setSource(source);
        f.setScans(scans);
        return f;
    }

    @Test
    void tokensDropStopwordsAccentsAndSingleLetters() {
        assertThat(FoodSearchServiceImpl.tokens("Riz de l'Inde au poulet")).containsExactly("riz", "inde", "poulet");
        assertThat(FoodSearchServiceImpl.tokens("Crème fraîche")).containsExactly("creme"); // « fraîche » est un mot vide
    }

    @Test
    void blankQueryReturnsNothingWithoutTouchingTheDatabase() {
        assertThat(service.search("  ", 5)).isEmpty();
        assertThat(service.search("de la", 5)).isEmpty(); // que des mots vides
        verifyNoInteractions(repo);
    }

    @Test
    void genericFoodWithAShortNameBeatsAPopularProcessedProduct() {
        var generic = food("gen-riz", "Riz blanc", null, FoodSource.GENERIC, 0);
        var galettes = food("111", "Galettes de riz soufflé au chocolat", "Marque", FoodSource.OFF_DUMP, 5000);
        when(repo.candidates(eq("riz"), any(Limit.class))).thenReturn(List.of(galettes, generic));

        assertThat(service.search("riz", 10)).extracting(FoodReference::getCode).containsExactly("gen-riz", "111");
    }

    @Test
    void candidatesWithNoWordInTheirNameAreDropped() {
        var pasta = food("222", "Pâtes complètes", "Riz Express", FoodSource.OFF_DUMP, 10); // « riz » seulement en marque
        when(repo.candidates(eq("riz"), any(Limit.class))).thenReturn(List.of(pasta));

        assertThat(service.search("riz", 10)).isEmpty();
    }

    @Test
    void pluralAndSingularMatch() {
        var tomatoes = food("gen-tomate", "Tomates", null, FoodSource.GENERIC, 0);
        when(repo.candidates(eq("tomate"), any(Limit.class))).thenReturn(List.of(tomatoes));

        assertThat(service.search("tomate", 10)).hasSize(1);
    }

    @Test
    void aRequestedBrandPutsTheBrandedProductFirst() {
        var plain = food("gen-poulet", "Poulet rôti", null, FoodSource.GENERIC, 0);
        var branded = food("333", "Poulet rôti", "Carrefour", FoodSource.OFF_DUMP, 100);
        when(repo.candidates(anyString(), any(Limit.class))).thenReturn(List.of(plain, branded));

        assertThat(service.search("poulet carrefour", 10)).extracting(FoodReference::getCode)
                .startsWith("333");
    }

    @Test
    void limitIsApplied() {
        when(repo.candidates(eq("riz"), any(Limit.class))).thenReturn(List.of(
                food("a", "Riz", null, FoodSource.GENERIC, 0), food("b", "Riz thaï", null, FoodSource.GENERIC, 0),
                food("c", "Riz complet", null, FoodSource.GENERIC, 0)));

        assertThat(service.search("riz", 2)).hasSize(2);
    }

    @Test
    void genericFoodHasNoThumbnailAndTheApiIsNotCalled() {
        when(repo.findById("gen-riz")).thenReturn(Optional.of(food("gen-riz", "Riz", null, FoodSource.GENERIC, 0)));
        assertThat(service.imageUrl("gen-riz")).isEmpty();
        verifyNoInteractions(api);
    }

    @Test
    void thumbnailIsFetchedOnceThenCached() {
        var product = food("333", "Skyr", null, FoodSource.OFF_DUMP, 10);
        when(repo.findById("333")).thenReturn(Optional.of(product));
        when(api.imageUrl("333")).thenReturn(Optional.of("https://img.example/skyr.jpg"));

        assertThat(service.imageUrl("333")).contains("https://img.example/skyr.jpg");
        assertThat(service.imageUrl("333")).contains("https://img.example/skyr.jpg");

        verify(api, org.mockito.Mockito.times(1)).imageUrl("333");
        assertThat(product.getImageUrl()).isEqualTo("https://img.example/skyr.jpg");
    }

    @Test
    void apiFailureGivesNoThumbnailAndIsRetriedLater() {
        var product = food("333", "Skyr", null, FoodSource.OFF_DUMP, 10);
        when(repo.findById("333")).thenReturn(Optional.of(product));
        when(api.imageUrl("333")).thenThrow(new IllegalStateException("réseau"));

        assertThat(service.imageUrl("333")).isEmpty();
        assertThat(product.getImageUrl()).isNull(); // pas mémorisé : on réessaiera
    }

    @Test
    void unknownCodeHasNoThumbnail() {
        when(repo.findById("nope")).thenReturn(Optional.empty());
        assertThat(service.imageUrl("nope")).isEmpty();
    }
}
