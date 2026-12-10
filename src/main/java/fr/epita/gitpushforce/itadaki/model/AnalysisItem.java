package fr.epita.gitpushforce.itadaki.model;

import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import fr.epita.gitpushforce.itadaki.model.enums.ItemSource;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Un ingrédient identifié dans l'assiette, avec sa portion et ses valeurs nutritionnelles. */
@Entity
@Table(name = "analysis_item")
@Getter
@Setter
@NoArgsConstructor
public class AnalysisItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "analysis_id")
    private Analysis analysis;

    private int position;

    @Column(nullable = false, length = 255)
    private String name;

    private double grams;

    @Embedded
    private Nutrients nutrients = Nutrients.ZERO;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private ItemSource source;

    /** Référence du référentiel utilisée (code OFF ou gen-*), si trouvée. */
    @Column(length = 64)
    private String foodCode;

    @Column(length = 500)
    private String foodName;

    private double confidence;

    @Column(length = 500)
    private String note;
}
