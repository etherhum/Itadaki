package fr.epita.gitpushforce.itadaki.controller;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import fr.epita.gitpushforce.itadaki.ai.output.HealthInsights;
import fr.epita.gitpushforce.itadaki.exception.AiUnavailableException;
import fr.epita.gitpushforce.itadaki.exception.GlobalExceptionHandler;
import fr.epita.gitpushforce.itadaki.service.CoachService;
import fr.epita.gitpushforce.itadaki.service.CoachService.ChatMessage;
import fr.epita.gitpushforce.itadaki.service.InsightService;

import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class InsightControllerTest {

    private final InsightService insights = mock(InsightService.class);
    private final CoachService coach = mock(CoachService.class);
    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new InsightController(insights, coach))
            .setControllerAdvice(new GlobalExceptionHandler()).build();

    @Test
    void insightsDefaultToSevenDaysWithoutRefresh() throws Exception {
        when(insights.insights(anyInt(), anyBoolean())).thenReturn(new InsightService.InsightsResponse(
                LocalDate.now().minusDays(6), LocalDate.now(), 3, new HealthInsights("Bien", List.of(), List.of())));

        mvc.perform(get("/api/insights")).andExpect(status().isOk())
                .andExpect(jsonPath("$.mealCount").value(3))
                .andExpect(jsonPath("$.insights.summary").value("Bien"));
        verify(insights).insights(7, false);
    }

    @Test
    void insightsDaysAreClampedBetween1And31() throws Exception {
        mvc.perform(get("/api/insights").param("days", "500").param("refresh", "true")).andExpect(status().isOk());
        verify(insights).insights(31, true);
        mvc.perform(get("/api/insights").param("days", "-4")).andExpect(status().isOk());
        verify(insights).insights(1, false);
    }

    @Test
    void anUnavailableModelIs502() throws Exception {
        when(insights.insights(anyInt(), anyBoolean())).thenThrow(new AiUnavailableException("Ollama arrêté", null));
        mvc.perform(get("/api/insights")).andExpect(status().isBadGateway());
    }

    @Test
    void chatReturnsTheCoachAnswer() throws Exception {
        when(coach.chat("combien hier ?")).thenReturn(new ChatMessage("assistant", "**1 800 kcal**", "<p>x</p>"));

        mvc.perform(post("/api/coach/chat").contentType(MediaType.APPLICATION_JSON)
                .content("{\"message\":\"combien hier ?\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.role").value("assistant"))
                .andExpect(jsonPath("$.html").value("<p>x</p>"));
    }

    @Test
    void blankOrTooLongMessagesAreRejected() throws Exception {
        mvc.perform(post("/api/coach/chat").contentType(MediaType.APPLICATION_JSON).content("{\"message\":\" \"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/coach/chat").contentType(MediaType.APPLICATION_JSON)
                .content("{\"message\":\"" + "x".repeat(2001) + "\"}")).andExpect(status().isBadRequest());
        verify(coach, never()).chat(anyString());
    }

    @Test
    void historyAndResetAreDelegated() throws Exception {
        when(coach.history()).thenReturn(List.of(new ChatMessage("user", "salut", null)));

        mvc.perform(get("/api/coach/history")).andExpect(status().isOk()).andExpect(jsonPath("$[0].text").value("salut"));
        mvc.perform(delete("/api/coach/history")).andExpect(status().isNoContent());
        verify(coach).reset();
    }
}
