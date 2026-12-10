package fr.epita.gitpushforce.itadaki.service.impl;

import org.junit.jupiter.api.Test;

import fr.epita.gitpushforce.itadaki.model.UserProfile;
import fr.epita.gitpushforce.itadaki.model.enums.Goal;

import static org.assertj.core.api.Assertions.assertThat;

class ProfileServiceImplTest {

    @Test
    void mifflinStJeorForDefaultProfile() {
        // Femme, 25 ans, 170 cm, 65 kg : 10*65 + 6.25*170 - 5*25 - 161 = 1426.5
        var t = ProfileServiceImpl.targets(new UserProfile());
        assertThat(t.bmr()).isEqualTo(1427);
        assertThat(t.kcal()).isEqualTo(t.tdee());
        assertThat(t.custom()).isFalse();
    }

    @Test
    void goalAndCustomTargetAdjustCalories() {
        var p = new UserProfile();
        int maintain = ProfileServiceImpl.targets(p).kcal();
        p.setGoal(Goal.LOSE);
        assertThat(ProfileServiceImpl.targets(p).kcal()).isEqualTo(maintain - 500);
        p.setCustomKcalTarget(2200);
        var custom = ProfileServiceImpl.targets(p);
        assertThat(custom.kcal()).isEqualTo(2200);
        assertThat(custom.custom()).isTrue();
        // 25 % de 2200 kcal en protéines = 550 kcal = 137.5 g
        assertThat(custom.proteinsG()).isBetween(137, 138);
    }
}
