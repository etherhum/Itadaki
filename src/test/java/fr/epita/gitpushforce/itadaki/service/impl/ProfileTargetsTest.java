package fr.epita.gitpushforce.itadaki.service.impl;

import java.util.Optional;

import org.junit.jupiter.api.Test;

import fr.epita.gitpushforce.itadaki.dto.ProfileDto;
import fr.epita.gitpushforce.itadaki.model.UserProfile;
import fr.epita.gitpushforce.itadaki.model.enums.ActivityLevel;
import fr.epita.gitpushforce.itadaki.model.enums.Goal;
import fr.epita.gitpushforce.itadaki.model.enums.Sex;
import fr.epita.gitpushforce.itadaki.repository.UserProfileRepository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ProfileTargetsTest {

    private static UserProfile profile(Sex sex, int age, double height, double weight, ActivityLevel activity, Goal goal) {
        var p = new UserProfile();
        p.setSex(sex);
        p.setAge(age);
        p.setHeightCm(height);
        p.setWeightKg(weight);
        p.setActivityLevel(activity);
        p.setGoal(goal);
        return p;
    }

    @Test
    void maleBmrAddsFiveInsteadOfSubtracting161() {
        // 10*80 + 6.25*180 - 5*30 + 5 = 1780 ; sédentaire × 1,2 = 2136
        var t = ProfileServiceImpl.targets(profile(Sex.MALE, 30, 180, 80, ActivityLevel.SEDENTARY, Goal.MAINTAIN));
        assertThat(t.bmr()).isEqualTo(1780);
        assertThat(t.tdee()).isEqualTo(2136);
        assertThat(t.kcal()).isEqualTo(2136);
    }

    @Test
    void gainGoalAddsThreeHundredKcal() {
        var maintain = ProfileServiceImpl.targets(profile(Sex.MALE, 30, 180, 80, ActivityLevel.MODERATE, Goal.MAINTAIN));
        var gain = ProfileServiceImpl.targets(profile(Sex.MALE, 30, 180, 80, ActivityLevel.MODERATE, Goal.GAIN));
        assertThat(gain.kcal()).isEqualTo(maintain.kcal() + 300);
    }

    @Test
    void calorieTargetNeverDropsBelow1200() {
        var t = ProfileServiceImpl.targets(profile(Sex.FEMALE, 80, 150, 40, ActivityLevel.SEDENTARY, Goal.LOSE));
        assertThat(t.kcal()).isEqualTo(1200);
    }

    @Test
    void macroGramsFollowTheEnergySplit() {
        var p = new UserProfile();
        p.setCustomKcalTarget(2000); // 25 / 45 / 30 %
        var t = ProfileServiceImpl.targets(p);
        assertThat(t.proteinsG()).isEqualTo(125); // 500 kcal / 4
        assertThat(t.carbsG()).isEqualTo(225);    // 900 kcal / 4
        assertThat(t.fatG()).isEqualTo(67);       // 600 kcal / 9
        assertThat(t.fiberG()).isEqualTo(28);     // 14 g / 1000 kcal
    }

    @Test
    void updateRejectsASplitThatIsNot100Percent() {
        var repo = mock(UserProfileRepository.class);
        var service = new ProfileServiceImpl(repo);
        var dto = new ProfileDto("Paul", Sex.MALE, 30, 180, 80, ActivityLevel.LIGHT, Goal.MAINTAIN, null, 30, 40, 40, null);

        assertThatThrownBy(() -> service.update(dto)).isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("100");
        verify(repo, never()).save(any());
    }

    @Test
    void updateCopiesFieldsAndDefaultsABlankName() {
        var repo = mock(UserProfileRepository.class);
        var stored = new UserProfile();
        when(repo.findById(UserProfile.SINGLETON_ID)).thenReturn(Optional.of(stored));
        var service = new ProfileServiceImpl(repo);

        var result = service.update(new ProfileDto("  ", Sex.MALE, 41, 182, 78.5, ActivityLevel.ACTIVE, Goal.LOSE, 2300,
                30, 40, 30, null));

        assertThat(stored.getDisplayName()).isEqualTo("Moi");
        assertThat(stored.getAge()).isEqualTo(41);
        assertThat(stored.getGoal()).isEqualTo(Goal.LOSE);
        assertThat(stored.getUpdatedAt()).isNotNull();
        assertThat(result.targets().kcal()).isEqualTo(2300);
        assertThat(result.targets().custom()).isTrue();
    }

    @Test
    void currentCreatesTheSingletonProfileWhenMissing() {
        var repo = mock(UserProfileRepository.class);
        when(repo.findById(UserProfile.SINGLETON_ID)).thenReturn(Optional.empty());
        when(repo.save(any(UserProfile.class))).thenAnswer(inv -> inv.getArgument(0));

        var p = new ProfileServiceImpl(repo).current();

        assertThat(p.getId()).isEqualTo(UserProfile.SINGLETON_ID);
        verify(repo).save(p);
    }
}
