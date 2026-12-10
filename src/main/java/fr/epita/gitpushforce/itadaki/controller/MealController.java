package fr.epita.gitpushforce.itadaki.controller;

import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.TimeUnit;

import jakarta.validation.Valid;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import fr.epita.gitpushforce.itadaki.dto.Dtos.ConversationMessage;
import fr.epita.gitpushforce.itadaki.dto.Dtos.CorrectionRequest;
import fr.epita.gitpushforce.itadaki.dto.Dtos.ManualEditRequest;
import fr.epita.gitpushforce.itadaki.dto.Dtos.MealDetail;
import fr.epita.gitpushforce.itadaki.dto.Dtos.MealSummary;
import fr.epita.gitpushforce.itadaki.dto.Dtos.MealUpdateRequest;
import fr.epita.gitpushforce.itadaki.dto.Dtos.PageResult;
import fr.epita.gitpushforce.itadaki.model.enums.MealType;
import fr.epita.gitpushforce.itadaki.service.MealService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/meals")
@Tag(name = "Repas & analyses", description = "Photo d'un plat → analyse IA → corrections « ce n'est pas ça, c'est … »")
public class MealController {

    private final MealService service;

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Téléverser la photo d'un plat et l'analyser",
            description = "Stocke la photo (RustFS), l'analyse avec le modèle vision (Ollama), ancre les valeurs dans "
                    + "Open Food Facts et renvoie la tentative n°1. Peut prendre 20 à 60 s.")
    MealDetail create(
            @RequestPart("photo") MultipartFile photo,
            @Parameter(description = "Type de repas (déduit de l'heure si absent)") @RequestParam(required = false) MealType mealType,
            @Parameter(description = "Date et heure du repas (maintenant si absent)")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime eatenAt,
            @Parameter(description = "Indice optionnel pour l'IA (« plat libanais », « fait maison »…)")
            @RequestParam(required = false) String hint) throws IOException {
        if (photo.isEmpty()) {
            throw new IllegalArgumentException("Photo manquante");
        }
        return service.create(photo.getBytes(), mealType, eatenAt, hint);
    }

    @GetMapping
    @Operation(summary = "Historique des repas (du plus récent au plus ancien)")
    PageResult<MealSummary> list(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return service.list(from, to, Math.max(page, 0), Math.min(Math.max(size, 1), 100));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Détail d'un repas avec toutes ses tentatives d'analyse et leurs écarts")
    MealDetail get(@PathVariable long id) {
        return service.get(id);
    }

    @GetMapping(value = "/{id}/photo", produces = MediaType.IMAGE_JPEG_VALUE)
    @Operation(summary = "Photo du repas (JPEG normalisé)")
    ResponseEntity<byte[]> photo(@PathVariable long id) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.maxAge(7, TimeUnit.DAYS).cachePrivate())
                .contentType(MediaType.IMAGE_JPEG)
                .body(service.photo(id));
    }

    @PatchMapping("/{id}")
    @Operation(summary = "Modifier le type ou la date du repas")
    MealDetail update(@PathVariable long id, @RequestBody MealUpdateRequest request) {
        return service.update(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Supprimer un repas, sa photo et sa session IA")
    void delete(@PathVariable long id) {
        service.delete(id);
    }

    @PostMapping("/{id}/corrections")
    @Operation(summary = "« Ce n'est pas ça, c'est … » : relancer l'analyse avec une correction",
            description = "L'IA interprète la correction, ré-analyse la même photo en tenant compte de toutes les "
                    + "corrections précédentes (mémoire de session), recalcule les macros et ajoute une tentative.")
    MealDetail correct(@PathVariable long id, @Valid @RequestBody CorrectionRequest request) {
        return service.correct(id, request.feedback());
    }

    @PutMapping("/{id}/analyses/manual")
    @Operation(summary = "Corriger les valeurs à la main (nouvelle tentative, sans IA)")
    MealDetail manual(@PathVariable long id, @Valid @RequestBody ManualEditRequest request) {
        return service.manualEdit(id, request);
    }

    @PostMapping("/{id}/analyses/{analysisId}/select")
    @Operation(summary = "Retenir une tentative précédente pour le suivi")
    MealDetail select(@PathVariable long id, @PathVariable long analysisId) {
        return service.select(id, analysisId);
    }

    @GetMapping("/{id}/conversation")
    @Operation(summary = "Fil de la conversation avec l'IA (mémoire de session Spring AI)")
    List<ConversationMessage> conversation(@PathVariable long id) {
        return service.conversation(id);
    }
}
