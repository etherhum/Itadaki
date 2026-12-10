package fr.epita.gitpushforce.itadaki.service;

import java.util.List;
import java.util.Optional;

import fr.epita.gitpushforce.itadaki.model.FoodReference;

/**
 * Recherche d'aliments dans la base (aliments génériques + extrait Open Food Facts).
 *
 * <p>Deux temps : une requête SQL large ramène des candidats (LIKE sur chaque mot), puis Java
 * les classe avec un score de pertinence.
 */
public interface FoodSearchService {

    Optional<FoodReference> findByCode(String code);

    /**
     * Vignette d'un produit Open Food Facts, résolue une seule fois puis mémorisée en base.
     * Vide pour les aliments génériques, les produits sans photo ou si l'API est injoignable.
     */
    Optional<String> imageUrl(String code);

    List<FoodReference> search(String query, int limit);
}
