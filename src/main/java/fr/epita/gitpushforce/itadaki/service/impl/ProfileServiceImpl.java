package fr.epita.gitpushforce.itadaki.service.impl;

import java.time.Instant;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import fr.epita.gitpushforce.itadaki.dto.NutritionTargets;
import fr.epita.gitpushforce.itadaki.dto.ProfileDto;
import fr.epita.gitpushforce.itadaki.model.UserProfile;
import fr.epita.gitpushforce.itadaki.model.enums.Sex;
import fr.epita.gitpushforce.itadaki.repository.UserProfileRepository;
import fr.epita.gitpushforce.itadaki.service.ProfileService;

import lombok.RequiredArgsConstructor;

/** Profil unique et calcul des objectifs (Mifflin-St Jeor × activité + ajustement d'objectif). */
@RequiredArgsConstructor
@Service
public class ProfileServiceImpl implements ProfileService {

    private final UserProfileRepository repository;

    @Transactional
    @Override
    public UserProfile current() {
        return repository.findById(UserProfile.SINGLETON_ID).orElseGet(() -> repository.save(new UserProfile()));
    }

    @Transactional
    @Override
    public ProfileDto get() {
        return toDto(current());
    }

    @Transactional
    @Override
    public ProfileDto update(ProfileDto dto) {
        if (dto.proteinPct() + dto.carbsPct() + dto.fatPct() != 100) {
            throw new IllegalArgumentException("La répartition protéines + glucides + lipides doit faire 100 %");
        }
        UserProfile p = current();
        p.setDisplayName(dto.displayName() == null || dto.displayName().isBlank() ? "Moi" : dto.displayName());
        p.setSex(dto.sex());
        p.setAge(dto.age());
        p.setHeightCm(dto.heightCm());
        p.setWeightKg(dto.weightKg());
        p.setActivityLevel(dto.activityLevel());
        p.setGoal(dto.goal());
        p.setCustomKcalTarget(dto.customKcalTarget());
        p.setProteinPct(dto.proteinPct());
        p.setCarbsPct(dto.carbsPct());
        p.setFatPct(dto.fatPct());
        p.setUpdatedAt(Instant.now());
        return toDto(p);
    }

    @Transactional
    @Override
    public NutritionTargets targets() {
        return targets(current());
    }

    public static NutritionTargets targets(UserProfile p) {
        double bmr = 10 * p.getWeightKg() + 6.25 * p.getHeightCm() - 5 * p.getAge() + (p.getSex() == Sex.MALE ? 5 : -161);
        double tdee = bmr * p.getActivityLevel().factor();
        boolean custom = p.getCustomKcalTarget() != null;
        int kcal = custom ? p.getCustomKcalTarget() : (int) Math.round(Math.max(1200, tdee + p.getGoal().kcalAdjustment()));
        return new NutritionTargets(
                (int) Math.round(bmr),
                (int) Math.round(tdee),
                kcal,
                (int) Math.round(kcal * p.getProteinPct() / 100.0 / 4),
                (int) Math.round(kcal * p.getCarbsPct() / 100.0 / 4),
                (int) Math.round(kcal * p.getFatPct() / 100.0 / 9),
                (int) Math.round(kcal / 1000.0 * 14), // recommandation : 14 g de fibres / 1000 kcal
                custom);
    }

    private static ProfileDto toDto(UserProfile p) {
        return new ProfileDto(p.getDisplayName(), p.getSex(), p.getAge(), p.getHeightCm(), p.getWeightKg(),
                p.getActivityLevel(), p.getGoal(), p.getCustomKcalTarget(), p.getProteinPct(), p.getCarbsPct(),
                p.getFatPct(), targets(p));
    }
}
