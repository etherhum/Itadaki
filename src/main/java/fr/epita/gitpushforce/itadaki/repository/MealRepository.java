package fr.epita.gitpushforce.itadaki.repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import fr.epita.gitpushforce.itadaki.model.Meal;

public interface MealRepository extends JpaRepository<Meal, Long> {

    @EntityGraph(attributePaths = "currentAnalysis")
    Page<Meal> findByEatenAtBetweenOrderByEatenAtDesc(LocalDateTime from, LocalDateTime to, Pageable pageable);

    @EntityGraph(attributePaths = "currentAnalysis")
    List<Meal> findByEatenAtBetweenOrderByEatenAtAsc(LocalDateTime from, LocalDateTime to);

    @Query("select m from Meal m left join fetch m.analyses where m.id = :id")
    Optional<Meal> findWithAnalyses(Long id);
}
