package fr.epita.gitpushforce.itadaki.service;

import fr.epita.gitpushforce.itadaki.dto.NutritionTargets;
import fr.epita.gitpushforce.itadaki.dto.ProfileDto;
import fr.epita.gitpushforce.itadaki.model.UserProfile;

public interface ProfileService {

    UserProfile current();

    ProfileDto get();

    ProfileDto update(ProfileDto dto);

    NutritionTargets targets();
}
