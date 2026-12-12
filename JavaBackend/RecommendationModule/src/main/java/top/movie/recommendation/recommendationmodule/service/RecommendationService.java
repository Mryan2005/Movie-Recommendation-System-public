package top.movie.recommendation.recommendationmodule.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ThreadLocalRandom;

/** 在随机推荐和个性化推荐之间选择，统一返回门户所需的电影信息。 */
@Service
public class RecommendationService {

    private static final Logger log = LoggerFactory.getLogger(RecommendationService.class);
    private static final int CANDIDATE_LIMIT = 200;

    private final RecommendationRepository repository;
    private final FeatureBuilder featureBuilder;
    private final InferenceService inference;

    public RecommendationService(RecommendationRepository repository, FeatureBuilder featureBuilder,
                                 InferenceService inference) {
        this.repository = repository;
        this.featureBuilder = featureBuilder;
        this.inference = inference;
    }

    /** 为已开启个性化的用户排序未看影片，其他情况按请求类型随机推荐。 */
    public Map<String, Object> getRecommendations(int userId, int topK, String type) {
        if (topK <= 0) {
            throw new IllegalArgumentException("topK must be positive");
        }
        var profile = repository.findOptedInUser(userId);
        if (profile.isEmpty() || !hasTrainingData()) {
            return randomRecommendations(topK, type);
        }

        List<Map<String, Object>> movies = repository.findCandidates(userId, type, CANDIDATE_LIMIT);
        if (movies.isEmpty()) {
            return Map.of("error", "No candidate movies");
        }

        var features = new RecommendationFeatures(profile.get(), repository.findEmotions(userId));
        float[][] batch = movies.stream()
                .map(features::forMovie)
                .map(featureBuilder::encode)
                .toArray(float[][]::new);
        float[] scores = inference.predict(batch);

        var recommendations = RecommendationRanker.sample(movies, scores, topK, ThreadLocalRandom.current())
                .stream()
                .map(result -> item(result.movie(), result.score()))
                .toList();
        return Map.of("user_id", userId, "top_k", topK, "recommendations", recommendations);
    }

    /** 仅探测失败时临时降级，下次请求重新检查，避免永久停留在冷启动模式。 */
    private boolean hasTrainingData() {
        try {
            return repository.hasTrainingData();
        } catch (DataAccessException failure) {
            log.warn("Training data check failed, using random recommendations for this request", failure);
            return false;
        }
    }

    private Map<String, Object> randomRecommendations(int topK, String type) {
        var recommendations = repository.findRandomMovies(type, topK).stream()
                .map(movie -> item(movie, 3.0f))
                .toList();
        return Map.of("user_id", -1, "top_k", topK, "recommendations", recommendations, "mode", "random");
    }

    private static Map<String, Object> item(Map<String, Object> movie, float score) {
        int id = ((Number) movie.get("movie_id")).intValue();
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("movie_id", id);
        result.put("predicted_rating", Math.round(score * 100.0) / 100.0);
        result.put("title", Objects.toString(movie.get("title"), "Movie #" + id));
        result.put("movie_tags", Objects.toString(movie.get("movie_tags"), ""));
        return result;
    }

    /** 返回本地推理服务的健康状态。 */
    public boolean isHealthy() {
        return inference.isHealthy();
    }
}
