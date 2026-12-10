package fr.epita.gitpushforce.itadaki.controller;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import fr.epita.gitpushforce.itadaki.exception.GlobalExceptionHandler;
import fr.epita.gitpushforce.itadaki.model.FoodReference;
import fr.epita.gitpushforce.itadaki.model.enums.FoodSource;
import fr.epita.gitpushforce.itadaki.service.FoodSearchService;

import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class FoodControllerTest {

    private final FoodSearchService search = mock(FoodSearchService.class);
    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new FoodController(search))
            .setControllerAdvice(new GlobalExceptionHandler()).build();

    private static FoodReference skyr() {
        var f = new FoodReference();
        f.setCode("3033");
        f.setName("Skyr nature");
        f.setSource(FoodSource.OFF_DUMP);
        f.setKcal100g(57);
        f.setProteins100g(10);
        return f;
    }

    @Test
    void searchReturnsFoodDtos() throws Exception {
        when(search.search("skyr", 10)).thenReturn(List.of(skyr()));

        mvc.perform(get("/api/foods/search").param("q", "skyr")).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].code").value("3033"))
                .andExpect(jsonPath("$[0].kcal100g").value(57.0))
                .andExpect(jsonPath("$[0].source").value("OFF_DUMP"));
    }

    @Test
    void searchLimitIsClampedBetween1And50() throws Exception {
        when(search.search(anyString(), anyInt())).thenReturn(List.of());

        mvc.perform(get("/api/foods/search").param("q", "riz").param("limit", "999")).andExpect(status().isOk());
        verify(search).search("riz", 50);
        mvc.perform(get("/api/foods/search").param("q", "riz").param("limit", "-3")).andExpect(status().isOk());
        verify(search).search("riz", 1);
    }

    @Test
    void searchWithoutQueryIs400() throws Exception {
        mvc.perform(get("/api/foods/search")).andExpect(status().isBadRequest());
    }

    @Test
    void unknownFoodIs404() throws Exception {
        when(search.findByCode("nope")).thenReturn(Optional.empty());
        mvc.perform(get("/api/foods/nope")).andExpect(status().isNotFound());
    }

    @Test
    void knownFoodIsReturned() throws Exception {
        when(search.findByCode("3033")).thenReturn(Optional.of(skyr()));
        mvc.perform(get("/api/foods/3033")).andExpect(status().isOk()).andExpect(jsonPath("$.name").value("Skyr nature"));
    }

    @Test
    void imageRedirectsToTheOpenFoodFactsThumbnail() throws Exception {
        when(search.imageUrl("3033")).thenReturn(Optional.of("https://images.example/skyr.jpg"));

        mvc.perform(get("/api/foods/3033/image")).andExpect(status().isFound())
                .andExpect(header().string("Location", "https://images.example/skyr.jpg"));
    }

    @Test
    void imageIs404WhenThereIsNone() throws Exception {
        when(search.imageUrl("gen-riz")).thenReturn(Optional.empty());
        mvc.perform(get("/api/foods/gen-riz/image")).andExpect(status().isNotFound());
    }
}
