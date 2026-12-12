package top.movie.recommendation.recommendationmodule.service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.random.RandomGenerator;

final class RecommendationRanker {

    private RecommendationRanker() {
    }

    record ScoredMovie(Map<String, Object> movie, float score) {
    }

    /** 以模型原始评分排序，从前 3K 名中无放回抽取 K 部，展示时才对评分取整。 */
    static List<ScoredMovie> sample(List<Map<String, Object>> candidates, float[] scores,
                                    int topK, RandomGenerator random) {
        if (topK <= 0) {
            throw new IllegalArgumentException("topK must be positive");
        }
        if (scores.length != candidates.size()) {
            throw new IllegalStateException("Prediction count does not match candidate count");
        }
        List<ScoredMovie> ranked = new ArrayList<>(candidates.size());
        for (int i = 0; i < scores.length; i++) {
            if (!Float.isFinite(scores[i])) {
                throw new IllegalStateException("Non-finite prediction at index " + i);
            }
            ranked.add(new ScoredMovie(candidates.get(i), scores[i]));
        }
        ranked.sort(Comparator.comparingDouble(ScoredMovie::score).reversed());
        int poolSize = (int) Math.min(3L * topK, ranked.size());
        List<ScoredMovie> pool = ranked.subList(0, poolSize);
        Collections.shuffle(pool, random);
        return List.copyOf(pool.subList(0, Math.min(topK, poolSize)));
    }
}
