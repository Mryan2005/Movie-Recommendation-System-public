package top.movie.recommendation.recommendationmodule.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.*;

/**
 * 推荐服务 — 从 DB 提取特征 → FeatureBuilder 编码 → InferenceService 推理 → Top-K 排序.
 */
@Service
public class RecommendationService {

    private static final Logger log = LoggerFactory.getLogger(RecommendationService.class);

    private final JdbcTemplate jdbc;
    private final FeatureBuilder featureBuilder;
    private final InferenceService inference;

    public RecommendationService(JdbcTemplate jdbc, FeatureBuilder featureBuilder, InferenceService inference) {
        this.jdbc = jdbc;
        this.featureBuilder = featureBuilder;
        this.inference = inference;
    }

    /**
     * 为用户生成 Top-K 推荐.
     */
    public Map<String, Object> recommend(int userId, int topK) {
        // 1. 获取用户特征
        Map<String, Object> userFeat = fetchUser(userId);
        if (userFeat.isEmpty()) {
            return Map.of("error", "User " + userId + " not found");
        }
        userFeat.putAll(fetchUserEmotion(userId));

        // 2. 获取候选电影
        List<Map<String, Object>> candidates = fetchCandidates(userId, 500);
        if (candidates.isEmpty()) {
            return Map.of("error", "No candidate movies");
        }

        log.info("User {}: {} candidates", userId, candidates.size());

        // 3. 为每个候选拼接完整特征并编码
        List<float[]> featureRows = new ArrayList<>();
        List<Integer> movieIds = new ArrayList<>();

        // 缓存电影特征
        Map<Integer, Map<String, Object>> movieCache = new LinkedHashMap<>();
        for (Map<String, Object> cand : candidates) {
            int mid = ((Number) cand.get("movie_id")).intValue();
            if (!movieCache.containsKey(mid)) {
                movieCache.put(mid, fetchMovie(mid));
            }
            Map<String, Object> feat = new LinkedHashMap<>(userFeat);
            feat.putAll(movieCache.get(mid));
            movieIds.add(mid);
            featureRows.add(featureBuilder.encode(feat));
        }

        // 4. 批量推理
        float[][] input = featureRows.toArray(new float[0][]);
        float[] scores = inference.predict(input);

        // 5. 排序
        List<int[]> scored = new ArrayList<>();
        for (int i = 0; i < scores.length; i++) {
            scored.add(new int[]{movieIds.get(i), i});
        }
        scored.sort((a, b) -> Float.compare(scores[b[1]], scores[a[1]]));

        // 6. 构建结果
        List<Map<String, Object>> recommendations = new ArrayList<>();
        for (int i = 0; i < Math.min(topK, scored.size()); i++) {
            int mid = scored.get(i)[0];
            int idx = scored.get(i)[1];
            Map<String, Object> movie = movieCache.get(mid);
            recommendations.add(Map.of(
                    "movie_id", mid,
                    "predicted_rating", (Object) Math.round(scores[idx] * 100.0) / 100.0,
                    "title", movie.getOrDefault("title", "Movie #" + mid)
            ));
        }

        return Map.of("user_id", userId, "top_k", topK, "recommendations", recommendations);
    }

    // ---- DB queries ----

    private Map<String, Object> fetchUser(int userId) {
        String sql = """
            SELECT u.id AS user_id,
                   COALESCE(AVG(mc.rating), 3.0) AS user_avg_rating,
                   COUNT(DISTINCT mc.id) AS user_comment_count,
                   COUNT(DISTINCT ufa.actor_id) AS user_fav_actor_count,
                   COUNT(DISTINCT ufr.anime_character_id) AS user_fav_role_count,
                   COUNT(DISTINCT ufm.movie_id) AS user_fav_movie_count
            FROM User u
            LEFT JOIN movie_comment mc ON mc.user_id = u.id AND mc.is_blocked = FALSE
            LEFT JOIN UserFavoriteActor ufa ON ufa.user_id = u.id
            LEFT JOIN UserFavoriteAnimeCharacter ufr ON ufr.user_id = u.id
            LEFT JOIN UserFavoriteMovie ufm ON ufm.user_id = u.id
            WHERE u.id = ?
            GROUP BY u.id
        """;
        List<Map<String, Object>> rows = jdbc.queryForList(sql, userId);
        return rows.isEmpty() ? Map.of() : rows.get(0);
    }

    private Map<String, Object> fetchUserEmotion(int userId) {
        String sql = """
            SELECT
                COALESCE(COUNT(DISTINCT cet.id), 0) AS user_emotion_tag_count,
                COALESCE(
                    (SELECT cet2.emotion_category FROM movie_comment mc2
                     JOIN CommentEmotionTag cet2 ON cet2.comment_id = mc2.id
                     WHERE mc2.user_id = mc.user_id AND cet2.comment_type = 'movie'
                     GROUP BY cet2.emotion_category ORDER BY COUNT(*) DESC LIMIT 1),
                    'unknown'
                ) AS user_top_emotion_tag,
                COALESCE(
                    (SELECT cet3.sentiment FROM movie_comment mc3
                     JOIN CommentEmotionTag cet3 ON cet3.comment_id = mc3.id
                     WHERE mc3.user_id = mc.user_id AND cet3.sentiment IS NOT NULL
                     GROUP BY cet3.sentiment ORDER BY COUNT(*) DESC LIMIT 1),
                    'neutral'
                ) AS user_sentiment
            FROM movie_comment mc
            JOIN CommentEmotionTag cet ON cet.comment_id = mc.id
            WHERE mc.user_id = ?
        """;
        List<Map<String, Object>> rows = jdbc.queryForList(sql, userId);
        return rows.isEmpty() ? Map.of("user_emotion_tag_count", 0,
                "user_top_emotion_tag", "unknown", "user_sentiment", "neutral") : rows.get(0);
    }

    private List<Map<String, Object>> fetchCandidates(int userId, int limit) {
        String sql = """
            SELECT m.id AS movie_id FROM Movie m
            WHERE m.id NOT IN (
                SELECT movie_id FROM UserRateMovie WHERE user_id = ? AND isBlocked = FALSE
                UNION
                SELECT movie_id FROM movie_comment WHERE user_id = ? AND is_blocked = FALSE
            )
            ORDER BY RAND()
            LIMIT ?
        """;
        return jdbc.queryForList(sql, userId, userId, limit);
    }

    private Map<String, Object> fetchMovie(int movieId) {
        String sql = """
            SELECT m.id AS movie_id, m.title, m.genre, m.main_type, m.language,
                   m.director, m.country_region, m.runtime,
                   COALESCE(m.movie_tags, '') AS movie_tags,
                   COALESCE(AVG(mc.rating), 3.0) AS movie_avg_rating,
                   COUNT(DISTINCT mc.id) AS movie_comment_count,
                   COUNT(DISTINCT ufm.user_id) AS movie_fav_count
            FROM Movie m
            LEFT JOIN movie_comment mc ON mc.movie_id = m.id AND mc.is_blocked = FALSE
            LEFT JOIN UserFavoriteMovie ufm ON ufm.movie_id = m.id
            WHERE m.id = ?
            GROUP BY m.id
        """;
        List<Map<String, Object>> rows = jdbc.queryForList(sql, movieId);
        return rows.isEmpty() ? Map.of() : rows.get(0);
    }
}
