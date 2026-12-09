package fr.epita.gitpushforce.itadaki.ai.tool;

import java.time.LocalDate;
import java.util.List;

import fr.epita.gitpushforce.itadaki.profile.ProfileDto;
import fr.epita.gitpushforce.itadaki.profile.ProfileService;
import fr.epita.gitpushforce.itadaki.tracking.StatsDtos.DailySummary;
import fr.epita.gitpushforce.itadaki.tracking.StatsDtos.MealBrief;
import fr.epita.gitpushforce.itadaki.tracking.StatsService;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

/**
 * Outils du coach : le modèle va lui-même lire l'historique réel de l'utilisateur
 * au lieu d'inventer des chiffres (« qu'ai-je mangé mardi ? »).
 */
@RequiredArgsConstructor
@Component
public class HistoryTools {

    private final StatsService stats;
    private final ProfileService profiles;

    @Tool(name = "getDailySummary", description = "Totaux nutritionnels d'une journée, objectifs journaliers et repas de la journée.")
    public DailySummary getDailySummary(@ToolParam(description = "Date au format AAAA-MM-JJ") String date) {
        return stats.daily(LocalDate.parse(date.strip()));
    }

    @Tool(name = "getMealsBetween", description = "Liste des repas analysés entre deux dates incluses (31 jours maximum).")
    public List<MealBrief> getMealsBetween(
            @ToolParam(description = "Date de début AAAA-MM-JJ") String from,
            @ToolParam(description = "Date de fin AAAA-MM-JJ") String to) {
        LocalDate end = LocalDate.parse(to.strip());
        LocalDate start = LocalDate.parse(from.strip());
        return stats.mealBriefs(start.isBefore(end.minusDays(30)) ? end.minusDays(30) : start, end);
    }

    @Tool(name = "getProfileAndTargets", description = "Profil de l'utilisateur et objectifs journaliers (kcal, macros, fibres).")
    public ProfileDto getProfileAndTargets() {
        return profiles.get();
    }
}
