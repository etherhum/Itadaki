package fr.epita.gitpushforce.itadaki.controller;

import java.time.LocalDate;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import fr.epita.gitpushforce.itadaki.dto.StatsDtos.DailySummary;
import fr.epita.gitpushforce.itadaki.dto.StatsDtos.PeriodSummary;
import fr.epita.gitpushforce.itadaki.dto.StatsDtos.Trend;
import fr.epita.gitpushforce.itadaki.service.StatsService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/stats")
@Tag(name = "Suivi", description = "Consommation journalière et évolution")
public class StatsController {

    private final StatsService stats;

    @GetMapping("/daily")
    @Operation(summary = "Bilan d'une journée (aujourd'hui par défaut) face aux objectifs")
    DailySummary daily(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return stats.daily(date == null ? LocalDate.now() : date);
    }

    @GetMapping("/trend")
    @Operation(summary = "Évolution jour par jour (30 derniers jours par défaut)")
    Trend trend(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        LocalDate end = to == null ? LocalDate.now() : to;
        LocalDate start = from == null ? end.minusDays(29) : from;
        check(start, end);
        return stats.trend(start, end);
    }

    @GetMapping("/summary")
    @Operation(summary = "Synthèse d'une période (7 derniers jours par défaut)")
    PeriodSummary summary(@RequestParam(defaultValue = "7") int days) {
        LocalDate end = LocalDate.now();
        return stats.summary(end.minusDays(Math.max(1, Math.min(days, 366)) - 1L), end);
    }

    private static void check(LocalDate from, LocalDate to) {
        if (from.isAfter(to) || StatsService.daysBetween(from, to) > 366) {
            throw new IllegalArgumentException("Période invalide (366 jours maximum)");
        }
    }
}
