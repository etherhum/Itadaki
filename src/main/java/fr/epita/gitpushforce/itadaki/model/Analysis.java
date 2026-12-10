package fr.epita.gitpushforce.itadaki.model;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.CascadeType;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Lob;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;

import fr.epita.gitpushforce.itadaki.ai.output.CorrectionIntent;
import fr.epita.gitpushforce.itadaki.model.enums.AnalysisTrigger;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Une tentative d'analyse d'une photo (initiale, correction IA ou édition manuelle). */
@Entity
@Table(name = "analysis")
@Getter
@Setter
@NoArgsConstructor
public class Analysis {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "meal_id")
    private Meal meal;

    private int attemptNumber;

    @Enumerated(EnumType.STRING)
    @Column(name = "trigger_type", nullable = false, length = 16)
    private AnalysisTrigger trigger;

    /** Message de l'utilisateur à l'origine de la tentative (« ce n'est pas du riz, c'est du quinoa »). */
    @Column(length = 2000)
    private String userFeedback;

    /** Ce que l'IA a compris de la correction (reformulation affichée à l'utilisateur). */
    @Column(length = 2000)
    private String correctionUnderstood;

    /** Correction structurée (JSON de CorrectionIntent) : rejouée comme contrainte aux tentatives suivantes. */
    @Lob
    private String correctionIntentJson;

    /** Résumé, par l'IA, de ce qui a changé par rapport à la tentative précédente. */
    @Column(length = 2000)
    private String changeSummary;

    @Column(nullable = false, length = 255)
    private String dishName;

    @Column(length = 2000)
    private String description;

    @Column(length = 100)
    private String cuisine;

    private double confidence;

    @ElementCollection
    @CollectionTable(name = "analysis_alternative", joinColumns = @JoinColumn(name = "analysis_id"))
    @OrderColumn(name = "position")
    @Column(name = "label", length = 255)
    private List<String> alternatives = new ArrayList<>();

    @Embedded
    private Nutrients totals = Nutrients.ZERO;

    private double totalGrams;

    /** Score nutritionnel du repas, 0 à 100. */
    private int healthScore;

    @Column(length = 1)
    private String healthGrade;

    @ElementCollection
    @CollectionTable(name = "analysis_warning", joinColumns = @JoinColumn(name = "analysis_id"))
    @OrderColumn(name = "position")
    @Column(name = "message", length = 500)
    private List<String> warnings = new ArrayList<>();

    @Column(length = 100)
    private String aiModel;

    private Long durationMs;
    private Integer promptTokens;
    private Integer completionTokens;

    @Column(nullable = false)
    private Instant createdAt;

    @OneToMany(mappedBy = "analysis", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("position ASC")
    private List<AnalysisItem> items = new ArrayList<>();

    public void addItem(AnalysisItem item) {
        item.setAnalysis(this);
        item.setPosition(items.size());
        items.add(item);
    }
}
