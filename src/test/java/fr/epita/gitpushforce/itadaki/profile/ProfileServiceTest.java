package fr.epita.gitpushforce.itadaki.profile;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ProfileServiceTest {

    @Test
    void mifflinStJeorForDefaultProfile() {
        // Femme, 25 ans, 170 cm, 65 kg : 10*65 + 6.25*170 - 5*25 - 161 = 1426.5
        var t = ProfileService.targets(new UserProfile());
        assertThat(t.bmr()).isEqualTo(1427);
        assertThat(t.kcal()).isEqualTo(t.tdee());
        assertThat(t.custom()).isFalse();
    }

    @Test
    void goalAndCustomTargetAdjustCalories() {
        var p = new UserProfile();
        int maintain = ProfileService.targets(p).kcal();
        p.setGoal(Goal.LOSE);
        assertThat(ProfileService.targets(p).kcal()).isEqualTo(maintain - 500);
        p.setCustomKcalTarget(2200);
        var custom = ProfileService.targets(p);
        assertThat(custom.kcal()).isEqualTo(2200);
        assertThat(custom.custom()).isTrue();
        // 25 % de 2200 kcal en protéines = 550 kcal = 137.5 g
        assertThat(custom.proteinsG()).isBetween(137, 138);
    }
}
