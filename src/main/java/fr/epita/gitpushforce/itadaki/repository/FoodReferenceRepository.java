package fr.epita.gitpushforce.itadaki.repository;

import java.util.List;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import fr.epita.gitpushforce.itadaki.model.FoodReference;
import fr.epita.gitpushforce.itadaki.model.enums.FoodSource;

public interface FoodReferenceRepository extends JpaRepository<FoodReference, String> {

    /** Pré-sélection large par le token le plus discriminant ; le classement fin est fait en Java. */
    @Query("""
            select f from FoodReference f
            where f.normalizedName like concat('%', :token, '%')
               or lower(f.brands) like concat('%', :token, '%')
            order by case when f.source = fr.epita.gitpushforce.itadaki.model.enums.FoodSource.GENERIC then 0 else 1 end,
                     f.scans desc
            """)
    List<FoodReference> candidates(String token, Limit limit);

    long countBySource(FoodSource source);

    @Query("select f.code from FoodReference f where f.source = :source")
    List<String> findCodesBySource(FoodSource source);
}
