package top.movie.recommendation.recommendationmodule.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.QueryTimeoutException;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.InstanceOfAssertFactories.LIST;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RecommendationServiceTest {

    @Mock RecommendationRepository repository;
    @Mock FeatureBuilder encoder;
    @Mock InferenceService inference;
    @InjectMocks RecommendationService service;

    @ParameterizedTest
    @ValueSource(ints = {0, -1})
    void rejectsInvalidTopKBeforeQuerying(int topK) {
        assertThatIllegalArgumentException().isThrownBy(() -> service.getRecommendations(7, topK, null));
        verifyNoInteractions(repository, encoder, inference);
    }

    @ParameterizedTest
    @ValueSource(strings = {"动画", "电视剧", "电影"})
    void unknownOrOptedOutUsersKeepTheRequestedTypeWithoutReadingPersonalHistory(String type) {
        when(repository.findOptedInUser(7)).thenReturn(Optional.empty());
        when(repository.findRandomMovies(type, 3)).thenReturn(List.of(Map.of("movie_id", 8, "title", "测试")));

        assertThat(service.getRecommendations(7, 3, type)).isEqualTo(Map.of(
                "mode", "random", "user_id", -1, "top_k", 3,
                "recommendations", List.of(Map.of("movie_id", 8, "predicted_rating", 3.0,
                        "title", "测试", "movie_tags", ""))));
        verify(repository).findOptedInUser(7);
        verify(repository).findRandomMovies(type, 3);
        verifyNoMoreInteractions(repository);
        verifyNoInteractions(encoder, inference);
    }

    @Test
    void retriesAfterFailureAndColdStartAndReportsEmptyCandidatesWithoutRunningInference() {
        when(repository.findOptedInUser(7)).thenReturn(Optional.of(Map.of("user_id", 7)));
        when(repository.hasTrainingData()).thenThrow(new QueryTimeoutException("timeout")).thenReturn(false, true);
        when(repository.findCandidates(7, "动画", 200)).thenReturn(List.of());

        assertThat(service.getRecommendations(7, 4, "动画")).containsEntry("mode", "random");
        assertThat(service.getRecommendations(7, 4, "动画")).containsEntry("mode", "random");
        assertThat(service.getRecommendations(7, 4, "动画")).containsOnlyKeys("error")
                .containsEntry("error", "No candidate movies");
        verify(repository, times(2)).findRandomMovies("动画", 4);
        verifyNoInteractions(encoder, inference);
    }

    @Test
    void combinesFeaturesWithoutDoubleCountingAndKeepsEachScoreWithItsMovie() {
        when(repository.findOptedInUser(7)).thenReturn(Optional.of(Map.of(
                "user_id", 7, "user_favorite_genres", "冒险， 科幻、冒险 ", "user_disliked_genres", "恐怖/惊悚")));
        when(repository.hasTrainingData()).thenReturn(true);
        when(repository.findEmotions(7)).thenReturn(Map.of("user_sentiment", "positive"));
        when(repository.findCandidates(7, "电影", 200)).thenReturn(List.of(
                Map.of("movie_id", 5, "title", "测试", "genre", " 冒险/ 科幻, 科幻、惊悚，惊悚 ", "movie_tags", "新片"),
                Map.of("movie_id", 6L)));
        when(encoder.encode(anyMap())).thenReturn(new float[]{1}, new float[]{2});
        when(inference.predict(any(float[][].class))).thenReturn(new float[]{4.126f, 3.1f});

        var result = service.getRecommendations(7, 3, "电影");

        ArgumentCaptor<Map<String, Object>> input = ArgumentCaptor.captor();
        verify(encoder, times(2)).encode(input.capture());
        assertThat(input.getAllValues().getFirst())
                .containsEntry("user_id", 7).containsEntry("movie_id", 5)
                .containsEntry("user_sentiment", "positive")
                .containsEntry("genre_match_score", 2).containsEntry("genre_dislike_match_score", -1);
        assertThat(input.getAllValues().getLast())
                .containsEntry("genre_match_score", 0).containsEntry("genre_dislike_match_score", 0)
                .doesNotContainKeys("genre", "title");
        ArgumentCaptor<float[][]> batch = ArgumentCaptor.captor();
        verify(inference).predict(batch.capture());
        assertThat(batch.getValue()).isDeepEqualTo(new float[][]{{1}, {2}});
        assertThat(result).containsOnlyKeys("user_id", "top_k", "recommendations")
                .containsEntry("user_id", 7).containsEntry("top_k", 3);
        assertThat(result.get("recommendations")).asInstanceOf(LIST).containsExactlyInAnyOrder(
                Map.of("movie_id", 5, "predicted_rating", 4.13, "title", "测试", "movie_tags", "新片"),
                Map.of("movie_id", 6, "predicted_rating", 3.1, "title", "Movie #6", "movie_tags", ""));
    }
}
