package fr.epita.gitpushforce.itadaki.model;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import fr.epita.gitpushforce.itadaki.model.enums.ActivityLevel;
import fr.epita.gitpushforce.itadaki.model.enums.Goal;
import fr.epita.gitpushforce.itadaki.model.enums.Sex;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Profil de l'utilisateur (POC mono-utilisateur : une seule ligne, id = 1). */
@Entity
@Table(name = "user_profile")
@Getter
@Setter
@NoArgsConstructor
public class UserProfile {

    public static final long SINGLETON_ID = 1L;

    @Id
    private Long id = SINGLETON_ID;

    @Column(length = 100)
    private String displayName = "Moi";

    @Enumerated(EnumType.STRING)
    @Column(length = 8)
    private Sex sex = Sex.FEMALE;

    private int age = 25;
    private double heightCm = 170;
    private double weightKg = 65;

    @Enumerated(EnumType.STRING)
    @Column(length = 16)
    private ActivityLevel activityLevel = ActivityLevel.LIGHT;

    @Enumerated(EnumType.STRING)
    @Column(length = 16)
    private Goal goal = Goal.MAINTAIN;

    /** Objectif calorique imposé par l'utilisateur ; sinon calculé (Mifflin-St Jeor). */
    private Integer customKcalTarget;

    /** Répartition cible de l'énergie, en % : protéines / glucides / lipides. */
    private int proteinPct = 25;
    private int carbsPct = 45;
    private int fatPct = 30;

    private Instant updatedAt;
}
