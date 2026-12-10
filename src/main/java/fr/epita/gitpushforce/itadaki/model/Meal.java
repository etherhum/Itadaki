package fr.epita.gitpushforce.itadaki.model;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;

import fr.epita.gitpushforce.itadaki.model.enums.MealType;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Un repas = une photo d'assiette et toutes les analyses successives qui en ont été faites. */
@Entity
@Table(name = "meal", indexes = @Index(name = "idx_meal_eaten_at", columnList = "eatenAt"))
@Getter
@Setter
@NoArgsConstructor
public class Meal {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 255)
    private String photoKey;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private MealType mealType;

    @Column(nullable = false)
    private LocalDateTime eatenAt;

    @Column(nullable = false)
    private Instant createdAt;

    /** Indice optionnel donné à l'upload (« plat libanais », « fait maison »…). */
    @Column(length = 500)
    private String userHint;

    /** Identifiant de la session Spring AI qui garde le fil des échanges avec le modèle. */
    @Column(nullable = false, length = 64)
    private String aiSessionId;

    /** Tentative retenue pour le suivi (la dernière par défaut, ou choisie par l'utilisateur). */
    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "current_analysis_id")
    private Analysis currentAnalysis;

    @OneToMany(mappedBy = "meal", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("attemptNumber ASC")
    private List<Analysis> analyses = new ArrayList<>();

    public void addAnalysis(Analysis analysis) {
        analysis.setMeal(this);
        analysis.setAttemptNumber(analyses.size() + 1);
        analyses.add(analysis);
    }
}
