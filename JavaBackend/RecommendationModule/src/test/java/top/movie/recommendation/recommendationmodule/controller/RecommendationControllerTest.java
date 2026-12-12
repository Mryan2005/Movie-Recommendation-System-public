package top.movie.recommendation.recommendationmodule.controller;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import top.movie.recommendation.recommendationmodule.service.RecommendationService;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.json.JsonCompareMode.STRICT;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class RecommendationControllerTest {

    @Mock private RecommendationService service;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(new RecommendationController(service)).build();
    }

    @Test
    @ExtendWith(OutputCaptureExtension.class)
    void defaultsToTwentyUnfilteredItemsWithoutLoggingUserId(CapturedOutput output) throws Exception {
        when(service.getRecommendations(87654321, 20, null)).thenReturn(Map.of(
                "user_id", 87654321, "top_k", 20, "recommendations", List.of(Map.of("movie_id", 42))));

        mvc.perform(get("/api/recommendations").param("userId", "87654321"))
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        {"success":true,"code":0,"message":"success",
                         "data":{"user_id":87654321,"top_k":20,"recommendations":[{"movie_id":42}]}}
                        """, STRICT));
        assertThat(output).doesNotContain("87654321");
    }

    @Test
    void forwardsTypeAndCountAndPreservesRandomMode() throws Exception {
        when(service.getRecommendations(-1, 1, "动画")).thenReturn(Map.of(
                "user_id", -1, "top_k", 1, "mode", "random", "recommendations", List.of()));

        mvc.perform(get("/api/recommendations").param("userId", "-1").param("topK", "1").param("type", "动画"))
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        {"success":true,"code":0,"message":"success",
                         "data":{"user_id":-1,"top_k":1,"mode":"random","recommendations":[]}}
                        """, STRICT));
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1, Integer.MIN_VALUE})
    void rejectsNonPositiveTopKBeforeCallingService(int topK) throws Exception {
        mvc.perform(get("/api/recommendations").param("userId", "7").param("topK", String.valueOf(topK)))
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        {"success":false,"code":400,"message":"topK must be positive","data":null}
                        """, STRICT));
        verifyNoInteractions(service);
    }

    @Test
    void requiresUserId() throws Exception {
        mvc.perform(get("/api/recommendations")).andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void returnsServiceErrorWhenNoCandidatesAreAvailable() throws Exception {
        when(service.getRecommendations(7, 20, null)).thenReturn(Map.of("error", "No candidate movies"));

        mvc.perform(get("/api/recommendations").param("userId", "7"))
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        {"success":false,"code":500,"message":"No candidate movies","data":null}
                        """, STRICT));
    }

    @Test
    void reportsCurrentModelHealthOnEveryRequest() throws Exception {
        when(service.isHealthy()).thenReturn(false, true);

        mvc.perform(get("/api/health"))
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        {"success":false,"code":503,"message":"DJL PyTorch model is not loaded properly","data":null}
                        """, STRICT));
        mvc.perform(get("/api/health"))
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        {"success":true,"code":0,"message":"success",
                         "data":"RecommendationModule is healthy (DJL PyTorch model is loaded)"}
                        """, STRICT));
    }
}
