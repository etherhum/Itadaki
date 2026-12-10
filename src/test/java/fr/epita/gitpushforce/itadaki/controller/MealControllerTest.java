package fr.epita.gitpushforce.itadaki.controller;

import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import fr.epita.gitpushforce.itadaki.dto.Dtos.ConversationMessage;
import fr.epita.gitpushforce.itadaki.dto.Dtos.MealDetail;
import fr.epita.gitpushforce.itadaki.dto.Dtos.PageResult;
import fr.epita.gitpushforce.itadaki.exception.GlobalExceptionHandler;
import fr.epita.gitpushforce.itadaki.exception.NotFoodException;
import fr.epita.gitpushforce.itadaki.exception.NotFoundException;
import fr.epita.gitpushforce.itadaki.model.enums.MealType;
import fr.epita.gitpushforce.itadaki.service.MealService;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class MealControllerTest {

    private final MealService service = mock(MealService.class);
    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new MealController(service))
            .setControllerAdvice(new GlobalExceptionHandler()).build();

    private static MealDetail detail(long id) {
        return new MealDetail(id, "/api/meals/" + id + "/photo", MealType.LUNCH, LocalDateTime.of(2026, 12, 9, 12, 30),
                null, null, null, List.of());
    }

    private static MockMultipartFile photo(byte[] bytes) {
        return new MockMultipartFile("photo", "kebab.jpg", "image/jpeg", bytes);
    }

    @Test
    void uploadReturns201WithTheFirstAnalysis() throws Exception {
        when(service.create(any(), eq(MealType.LUNCH), isNull(), eq("c'est libanais"))).thenReturn(detail(7));

        mvc.perform(multipart("/api/meals").file(photo(new byte[] { 1, 2, 3 }))
                .param("mealType", "LUNCH").param("hint", "c'est libanais"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(7));
        verify(service).create(new byte[] { 1, 2, 3 }, MealType.LUNCH, null, "c'est libanais");
    }

    @Test
    void emptyPhotoIs400AndNothingIsAnalysed() throws Exception {
        mvc.perform(multipart("/api/meals").file(photo(new byte[0]))).andExpect(status().isBadRequest());
        verify(service, never()).create(any(), any(), any(), any());
    }

    @Test
    void photoWithoutFoodIs422() throws Exception {
        when(service.create(any(), any(), any(), any())).thenThrow(new NotFoodException("un chat"));
        mvc.perform(multipart("/api/meals").file(photo(new byte[] { 1 }))).andExpect(status().isUnprocessableContent());
    }

    @Test
    void listClampsPageAndSize() throws Exception {
        when(service.list(any(), any(), anyInt(), anyInt())).thenReturn(new PageResult<>(List.of(), 0, 100, 0, 0));

        mvc.perform(get("/api/meals").param("page", "-5").param("size", "5000")).andExpect(status().isOk());
        verify(service).list(null, null, 0, 100);

        mvc.perform(get("/api/meals").param("size", "0")).andExpect(status().isOk());
        verify(service).list(null, null, 0, 1);
    }

    @Test
    void listDefaultsToTheFirstPageOf20() throws Exception {
        when(service.list(any(), any(), anyInt(), anyInt())).thenReturn(new PageResult<>(List.of(), 0, 20, 0, 0));
        mvc.perform(get("/api/meals")).andExpect(status().isOk());
        verify(service).list(null, null, 0, 20);
    }

    @Test
    void unknownMealIs404() throws Exception {
        when(service.get(99)).thenThrow(new NotFoundException("Repas", 99));
        mvc.perform(get("/api/meals/99")).andExpect(status().isNotFound());
    }

    @Test
    void photoIsServedAsJpegWithACacheHeader() throws Exception {
        when(service.photo(7)).thenReturn(new byte[] { 9, 8, 7 });

        mvc.perform(get("/api/meals/7/photo")).andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.IMAGE_JPEG))
                .andExpect(content().bytes(new byte[] { 9, 8, 7 }))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.header()
                        .string("Cache-Control", org.hamcrest.Matchers.containsString("max-age=604800")));
    }

    @Test
    void correctionIsPassedToTheService() throws Exception {
        when(service.correct(7, "ce n'est pas du riz, c'est du quinoa")).thenReturn(detail(7));

        mvc.perform(post("/api/meals/7/corrections").contentType(MediaType.APPLICATION_JSON)
                .content("{\"feedback\":\"ce n'est pas du riz, c'est du quinoa\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.id").value(7));
    }

    @Test
    void blankOrTooLongCorrectionIsRejected() throws Exception {
        mvc.perform(post("/api/meals/7/corrections").contentType(MediaType.APPLICATION_JSON)
                .content("{\"feedback\":\"   \"}")).andExpect(status().isBadRequest());
        mvc.perform(post("/api/meals/7/corrections").contentType(MediaType.APPLICATION_JSON)
                .content("{\"feedback\":\"" + "x".repeat(1001) + "\"}")).andExpect(status().isBadRequest());
        verify(service, never()).correct(anyLong(), any());
    }

    @Test
    void manualEditNeedsAtLeastOneItemWithAPositiveWeight() throws Exception {
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put("/api/meals/7/analyses/manual")
                .contentType(MediaType.APPLICATION_JSON).content("{\"dishName\":\"Bowl\",\"items\":[]}"))
                .andExpect(status().isBadRequest());
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put("/api/meals/7/analyses/manual")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"dishName\":\"Bowl\",\"items\":[{\"name\":\"riz\",\"grams\":0}]}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void selectingAnAttemptIsDelegated() throws Exception {
        when(service.select(7, 21)).thenReturn(detail(7));
        mvc.perform(post("/api/meals/7/analyses/21/select")).andExpect(status().isOk());
        verify(service).select(7, 21);
    }

    @Test
    void deleteReturns204() throws Exception {
        mvc.perform(delete("/api/meals/7")).andExpect(status().isNoContent());
        verify(service).delete(7);
    }

    @Test
    void conversationExposesTheAiMemory() throws Exception {
        when(service.conversation(7)).thenReturn(List.of(new ConversationMessage("USER", "Analyse cette photo", true),
                new ConversationMessage("ASSISTANT", "{\"dishName\":\"Kebab\"}", false)));

        mvc.perform(get("/api/meals/7/conversation")).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].withImage").value(true))
                .andExpect(jsonPath("$[1].role").value("ASSISTANT"));
    }
}
