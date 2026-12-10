package fr.epita.gitpushforce.itadaki.controller;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import fr.epita.gitpushforce.itadaki.dto.NutritionTargets;
import fr.epita.gitpushforce.itadaki.dto.ProfileDto;
import fr.epita.gitpushforce.itadaki.exception.GlobalExceptionHandler;
import fr.epita.gitpushforce.itadaki.model.enums.ActivityLevel;
import fr.epita.gitpushforce.itadaki.model.enums.Goal;
import fr.epita.gitpushforce.itadaki.model.enums.Sex;
import fr.epita.gitpushforce.itadaki.service.ProfileService;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ProfileControllerTest {

    private final ProfileService service = mock(ProfileService.class);
    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new ProfileController(service))
            .setControllerAdvice(new GlobalExceptionHandler()).build();

    private static final String VALID = """
            {"displayName":"Paul","sex":"MALE","age":30,"heightCm":180,"weightKg":75,
             "activityLevel":"MODERATE","goal":"MAINTAIN","customKcalTarget":null,
             "proteinPct":25,"carbsPct":45,"fatPct":30}""";

    private static ProfileDto dto() {
        return new ProfileDto("Paul", Sex.MALE, 30, 180, 75, ActivityLevel.MODERATE, Goal.MAINTAIN, null, 25, 45, 30,
                new NutritionTargets(1730, 2682, 2682, 168, 301, 89, 38, false));
    }

    @Test
    void getReturnsTheProfileWithItsTargets() throws Exception {
        when(service.get()).thenReturn(dto());

        mvc.perform(get("/api/profile")).andExpect(status().isOk())
                .andExpect(jsonPath("$.displayName").value("Paul"))
                .andExpect(jsonPath("$.targets.kcal").value(2682));
    }

    @Test
    void validPutIsDelegatedToTheService() throws Exception {
        when(service.update(any())).thenReturn(dto());

        mvc.perform(put("/api/profile").contentType(MediaType.APPLICATION_JSON).content(VALID))
                .andExpect(status().isOk()).andExpect(jsonPath("$.age").value(30));
        verify(service).update(any());
    }

    @Test
    void outOfRangeFieldsAreRejectedBeforeReachingTheService() throws Exception {
        mvc.perform(put("/api/profile").contentType(MediaType.APPLICATION_JSON)
                .content(VALID.replace("\"age\":30", "\"age\":5")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("age")));
        verify(service, never()).update(any());
    }

    @Test
    void missingEnumIsRejected() throws Exception {
        mvc.perform(put("/api/profile").contentType(MediaType.APPLICATION_JSON)
                .content(VALID.replace("\"sex\":\"MALE\",", "")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void serviceValidationErrorBecomesA400() throws Exception {
        when(service.update(any())).thenThrow(new IllegalArgumentException("La répartition doit faire 100 %"));

        mvc.perform(put("/api/profile").contentType(MediaType.APPLICATION_JSON).content(VALID))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("La répartition doit faire 100 %"));
    }
}
