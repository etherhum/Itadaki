package fr.epita.gitpushforce.itadaki.controller;

import java.net.URI;
import java.time.Duration;
import java.util.List;

import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import fr.epita.gitpushforce.itadaki.dto.FoodDto;
import fr.epita.gitpushforce.itadaki.exception.NotFoundException;
import fr.epita.gitpushforce.itadaki.service.FoodSearchService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/foods")
@Tag(name = "Aliments", description = "Référentiel nutritionnel (Open Food Facts + aliments génériques)")
public class FoodController {

    private final FoodSearchService search;

    @GetMapping("/search")
    @Operation(summary = "Rechercher un aliment par nom et marque (« skyr myrtille », « poulet carrefour »)")
    List<FoodDto> search(@RequestParam String q, @RequestParam(defaultValue = "10") int limit) {
        return search.search(q, Math.min(Math.max(limit, 1), 50)).stream().map(FoodDto::of).toList();
    }

    @GetMapping("/{code}")
    @Operation(summary = "Détail d'un aliment par code (code-barres OFF ou gen-*)")
    FoodDto get(@PathVariable String code) {
        return search.findByCode(code).map(FoodDto::of).orElseThrow(() -> new NotFoundException("Aliment", code));
    }

    @GetMapping("/{code}/image")
    @Operation(summary = "Vignette d'un produit : redirection vers la photo Open Food Facts (404 si aucune)")
    ResponseEntity<Void> image(@PathVariable String code) {
        // Le navigateur garde la réponse en cache : l'API n'est interrogée qu'une fois par produit.
        return search.imageUrl(code)
                .map(url -> ResponseEntity.status(HttpStatus.FOUND).location(URI.create(url))
                        .cacheControl(CacheControl.maxAge(Duration.ofDays(7))).<Void>build())
                .orElseGet(() -> ResponseEntity.notFound().cacheControl(CacheControl.maxAge(Duration.ofHours(1))).build());
    }
}
