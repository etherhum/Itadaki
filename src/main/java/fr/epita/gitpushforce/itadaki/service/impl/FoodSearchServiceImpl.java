package fr.epita.gitpushforce.itadaki.service.impl;

import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import fr.epita.gitpushforce.itadaki.client.OpenFoodFactsClient;
import fr.epita.gitpushforce.itadaki.model.FoodReference;
import fr.epita.gitpushforce.itadaki.model.enums.FoodSource;
import fr.epita.gitpushforce.itadaki.repository.FoodReferenceRepository;
import fr.epita.gitpushforce.itadaki.service.FoodSearchService;
import fr.epita.gitpushforce.itadaki.util.TextNormalizer;

import lombok.RequiredArgsConstructor;

/**
 * Recherche d'aliments dans la base (aliments génériques + extrait Open Food Facts).
 *
 * <p>Deux temps : une requête SQL large ramène des candidats (LIKE sur chaque mot), puis Java
 * les classe avec un score de pertinence ({@link #score}).
 */
@RequiredArgsConstructor
@Service
public class FoodSearchServiceImpl implements FoodSearchService {

    private static final Set<String> STOPWORDS = Set.of("de", "du", "des", "la", "le", "les", "l", "d", "au", "aux",
            "a", "et", "en", "avec", "the", "of", "with", "un", "une", "melange", "cuit", "cuits", "cuite", "cuites",
            "portion", "morceaux", "morceau", "tranche", "tranches", "maison", "frais", "fraiche", "nature");

    private final FoodReferenceRepository repository;
    private final OpenFoodFactsClient api;

    @Override
    public Optional<FoodReference> findByCode(String code) {
        return repository.findById(code);
    }

    /**
     * Vignette d'un produit Open Food Facts, résolue une seule fois puis mémorisée en base.
     * Vide pour les aliments génériques, les produits sans photo ou si l'API est injoignable.
     */
    @Transactional
    @Override
    public Optional<String> imageUrl(String code) {
        FoodReference food = repository.findById(code).orElse(null);
        if (food == null || food.getSource() == FoodSource.GENERIC) {
            return Optional.empty();
        }
        if (food.getImageUrl() == null) {
            try {
                food.setImageUrl(api.imageUrl(code).orElse(""));
            } catch (RuntimeException e) {
                return Optional.empty(); // API indisponible : on réessaiera à la prochaine demande
            }
        }
        return food.getImageUrl().isBlank() ? Optional.empty() : Optional.of(food.getImageUrl());
    }

    @Transactional(readOnly = true)
    @Override
    public List<FoodReference> search(String query, int limit) {
        List<String> tokens = tokens(query);
        if (tokens.isEmpty()) {
            return List.of();
        }
        // Candidats pour chaque mot (« poulet carrefour » : les poulets ET les produits Carrefour)
        var candidates = new LinkedHashMap<String, FoodReference>();
        for (String token : tokens) {
            repository.candidates(token, Limit.of(400)).forEach(f -> candidates.putIfAbsent(f.getCode(), f));
        }
        return candidates.values().stream()
                .map(f -> new Scored(f, score(f, tokens)))
                .filter(s -> s.score > 0.49)
                .sorted(Comparator.comparingDouble(Scored::score).reversed())
                .limit(limit)
                .map(Scored::food)
                .toList();
    }

    private record Scored(FoodReference food, double score) {
    }

    /**
     * Score de pertinence, en gros entre 0 et 1,5 :
     * <ul>
     * <li>base : part des mots de la requête trouvés dans le nom ou la marque (pluriels tolérés) ;</li>
     * <li>− 0,04 par mot du nom non demandé (« riz » préfère « Riz blanc » à « Galettes de riz soufflé au chocolat ») ;</li>
     * <li>+ 0,4 si la marque demandée correspond, sinon + 0,3 pour un aliment générique ;</li>
     * <li>+ 0,15 maximum selon la popularité du produit.</li>
     * </ul>
     */
    private static double score(FoodReference f, List<String> queryTokens) {
        Set<String> nameTokens = Set.copyOf(tokens(f.getName()));
        Set<String> brandTokens = f.getBrands() == null ? Set.of() : Set.copyOf(tokens(f.getBrands().replace(',', ' ')));
        long inName = queryTokens.stream().filter(q -> nameTokens.stream().anyMatch(n -> sameWord(n, q))).count();
        long inBrand = queryTokens.stream()
                .filter(q -> nameTokens.stream().noneMatch(n -> sameWord(n, q)))
                .filter(q -> brandTokens.stream().anyMatch(b -> sameWord(b, q)))
                .count();
        long matched = inName + inBrand;
        double coverage = (double) matched / queryTokens.size();
        if (coverage == 0 || inName == 0) {
            return 0; // une marque seule ne suffit pas : il faut au moins un mot du nom
        }
        double extra = Math.max(0, nameTokens.size() - inName);
        double s = coverage - 0.04 * extra;
        if (inBrand > 0) {
            s += 0.4; // marque demandée explicitement (« poulet carrefour ») : le produit passe devant le générique
        } else if (f.getSource() == FoodSource.GENERIC) {
            s += 0.3;
        }
        s += Math.min(0.15, Math.log10(1.0 + Math.max(0, f.getScans())) / 30);
        return s;
    }

    private static boolean sameWord(String a, String b) {
        return a.equals(b) || a.equals(b + "s") || b.equals(a + "s") || a.equals(b + "x") || b.equals(a + "x");
    }

    static List<String> tokens(String text) {
        return Arrays.stream(TextNormalizer.normalize(text).split(" "))
                .filter(t -> t.length() > 1 && !STOPWORDS.contains(t))
                .collect(Collectors.toList());
    }
}
