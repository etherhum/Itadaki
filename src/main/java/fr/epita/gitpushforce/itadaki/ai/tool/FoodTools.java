package fr.epita.gitpushforce.itadaki.ai.tool;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import fr.epita.gitpushforce.itadaki.model.FoodReference;
import fr.epita.gitpushforce.itadaki.service.FoodSearchService;

import lombok.RequiredArgsConstructor;

/**
 * Outil exposé au modèle (tool calling). Spring AI envoie au modèle le nom, la description et le schéma
 * des paramètres ; quand le modèle demande l'outil, Spring AI exécute la méthode Java et lui renvoie
 * le résultat en JSON. Le modèle choisit ensuite l'aliment le plus adapté parmi les candidats.
 */
@RequiredArgsConstructor
@Component
public class FoodTools {

    private final FoodSearchService search;

    /** Ce que le modèle reçoit pour chaque aliment candidat : valeurs pour 100 g. */
    public record FoodCandidate(String code, String name, String brand, String source,
            double kcal100g, double proteins100g, double carbs100g, double fat100g) {

        static FoodCandidate of(FoodReference f) {
            return new FoodCandidate(f.getCode(), f.getName(), f.getBrands(), f.getSource().name(),
                    f.getKcal100g(), f.getProteins100g(), f.getCarbs100g(), f.getFat100g());
        }
    }

    // Tous les ingrédients en un seul appel : gemma4 gère mal plusieurs appels d'outils en parallèle.
    @Tool(name = "searchFoods", description = """
            Recherche des aliments dans le référentiel nutritionnel (Open Food Facts + aliments génériques cuisinés).
            Passe en une seule fois la liste de tous les termes à chercher (noms d'aliments simples en français,
            ex. 'riz cuit', 'poulet rôti'). Renvoie, pour chaque terme, jusqu'à 5 aliments candidats avec leurs
            valeurs pour 100 g. Les sources GENERIC correspondent à des aliments tels que servis (cuits).""")
    public Map<String, List<FoodCandidate>> searchFoods(
            @ToolParam(description = "Termes de recherche, un par ingrédient") List<String> terms) {
        Map<String, List<FoodCandidate>> result = new LinkedHashMap<>();
        for (String term : terms == null ? List.<String>of() : terms) {
            result.put(term, search.search(term, 5).stream().map(FoodCandidate::of).toList());
        }
        return result;
    }
}
