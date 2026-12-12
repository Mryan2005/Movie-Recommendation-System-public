package top.movie.recommendation.recommendationmodule.service;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

class RecommendationRankerTest {

    private final Random random = new Random(42);
    private final List<Map<String, Object>> movies = IntStream.range(0, 8)
            .mapToObj(id -> Map.<String, Object>of("movie_id", id))
            .toList();

    @Test
    void samplesWithoutReplacementFromTheBestThreeTimesKUsingUnroundedScores() {
        float[] scores = {2.001f, 4, 5, 2.003f, 3, 4.5f, 1, 3.5f};
        var observed = new HashSet<Integer>();
        for (int run = 0; run < 50; run++) {
            var sample = RecommendationRanker.sample(movies, scores, 2, random);
            assertThat(sample).hasSize(2).doesNotHaveDuplicates();
            for (var result : sample) {
                int id = (Integer) result.movie().get("movie_id");
                assertThat(result.score()).isEqualTo(scores[id]);
                observed.add(id);
            }
        }
        assertThat(observed).containsExactlyInAnyOrder(1, 2, 3, 4, 5, 7);
    }

    @Test
    void oversizedRequestIsBoundedByAvailableMoviesEvenIfThreeTimesKOverflows() {
        var sample = RecommendationRanker.sample(movies, new float[8], Integer.MAX_VALUE, random);
        assertThat(sample).extracting(RecommendationRanker.ScoredMovie::movie)
                .containsExactlyInAnyOrderElementsOf(movies);
    }

    @Test
    void rejectsInvalidRequestsAndMisalignedPredictions() {
        assertThatIllegalArgumentException().isThrownBy(() ->
                RecommendationRanker.sample(movies, new float[8], 0, random));
        assertThatIllegalStateException().isThrownBy(() ->
                RecommendationRanker.sample(movies, new float[7], 2, random));
        float[] scores = new float[8];
        scores[3] = Float.NaN;
        assertThatIllegalStateException().isThrownBy(() ->
                RecommendationRanker.sample(movies, scores, 2, random));
    }
}
