package fr.epita.gitpushforce.itadaki.controller;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import fr.epita.gitpushforce.itadaki.exception.GlobalExceptionHandler;
import fr.epita.gitpushforce.itadaki.service.StatsService;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class StatsControllerTest {

    private final StatsService stats = mock(StatsService.class);
    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new StatsController(stats))
            .setControllerAdvice(new GlobalExceptionHandler()).build();

    @Test
    void dailyDefaultsToToday() throws Exception {
        mvc.perform(get("/api/stats/daily")).andExpect(status().isOk());
        verify(stats).daily(LocalDate.now());
    }

    @Test
    void dailyAcceptsAnIsoDate() throws Exception {
        mvc.perform(get("/api/stats/daily").param("date", "2026-12-01")).andExpect(status().isOk());
        verify(stats).daily(LocalDate.of(2026, 12, 1));
    }

    @Test
    void trendDefaultsToTheLast30Days() throws Exception {
        mvc.perform(get("/api/stats/trend")).andExpect(status().isOk());
        var end = LocalDate.now();
        verify(stats).trend(end.minusDays(29), end);
    }

    @Test
    void trendRejectsAReversedPeriod() throws Exception {
        mvc.perform(get("/api/stats/trend").param("from", "2026-12-10").param("to", "2026-12-01"))
                .andExpect(status().isBadRequest());
        verify(stats, never()).trend(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any());
    }

    @Test
    void trendRejectsAPeriodLongerThanAYear() throws Exception {
        mvc.perform(get("/api/stats/trend").param("from", "2024-01-01").param("to", "2026-01-01"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void summaryClampsTheNumberOfDays() throws Exception {
        mvc.perform(get("/api/stats/summary").param("days", "0")).andExpect(status().isOk());
        verify(stats).summary(LocalDate.now(), LocalDate.now());

        mvc.perform(get("/api/stats/summary").param("days", "99999")).andExpect(status().isOk());
        verify(stats).summary(LocalDate.now().minusDays(365), LocalDate.now());
    }

    @Test
    void summaryDefaultsToSevenDays() throws Exception {
        mvc.perform(get("/api/stats/summary")).andExpect(status().isOk());
        verify(stats).summary(LocalDate.now().minusDays(6), LocalDate.now());
    }
}
