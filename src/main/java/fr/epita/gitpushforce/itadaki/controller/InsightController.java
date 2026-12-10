package fr.epita.gitpushforce.itadaki.controller;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import fr.epita.gitpushforce.itadaki.service.CoachService;
import fr.epita.gitpushforce.itadaki.service.InsightService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

@RestController
@RequiredArgsConstructor
@Tag(name = "Conseils & coach", description = "Suggestions d'habitudes saines et coach conversationnel (IA)")
public class InsightController {

    record CoachRequest(@NotBlank @Size(max = 2000) String message) {
    }

    private final InsightService insights;
    private final CoachService coach;

    @GetMapping("/api/insights")
    @Operation(summary = "Bilan et conseils personnalisés générés par l'IA sur les N derniers jours")
    InsightService.InsightsResponse insights(@RequestParam(defaultValue = "7") int days,
            @RequestParam(defaultValue = "false") boolean refresh) {
        return insights.insights(Math.max(1, Math.min(days, 31)), refresh);
    }

    @PostMapping("/api/coach/chat")
    @Operation(summary = "Poser une question au coach (outils sur l'historique, mémoire de conversation)")
    CoachService.ChatMessage chat(@Valid @RequestBody CoachRequest request) {
        return coach.chat(request.message());
    }

    @GetMapping("/api/coach/history")
    @Operation(summary = "Historique de la conversation avec le coach")
    List<CoachService.ChatMessage> history() {
        return coach.history();
    }

    @DeleteMapping("/api/coach/history")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Effacer la conversation avec le coach")
    void reset() {
        coach.reset();
    }
}
