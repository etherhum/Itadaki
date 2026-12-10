package fr.epita.gitpushforce.itadaki.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import fr.epita.gitpushforce.itadaki.model.UserProfile;

public interface UserProfileRepository extends JpaRepository<UserProfile, Long> {
}
