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
    private volatile Boolean hasTrainingData;

    public RecommendationService(JdbcTemplate jdbc, FeatureBuilder featureBuilder, InferenceService inference) {
        this.jdbc = jdbc;
        this.featureBuilder = featureBuilder;
        this.inference = inference;
    }

    /** 检查系统是否有足够的训练数据（评分/评论），无数据时全走随机推荐 */
    private boolean hasTrainingData() {
        if (hasTrainingData != null) return hasTrainingData;
        try {
            Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM (SELECT user_id FROM movie_comment WHERE is_blocked = FALSE LIMIT 100) t",
                Integer.class);
            hasTrainingData = count != null && count > 0;
        } catch (Exception e) {
            hasTrainingData = false;
        }
        log.info("Training data check: hasData={}", hasTrainingData);
        return hasTrainingData;
    }

    /**
     * 为用户生成 Top-K 推荐 (更名对齐 Controller).
     */
    public Map<String, Object> getRecommendations(int userId, int topK, String type) {
        // 1. 获取用户特征
        Map<String, Object> userFeat = fetchUser(userId);
        if (userFeat.isEmpty()) {
            // 未登录或未知用户 → 按类型随机推荐
            log.info("User {} not found, returning random recommendations (type={})", userId, type);
            return getRandomRecommendations(topK, type);
        }

        // 如果用户关闭了推荐数据使用，返回随机推荐
        Object optIn = userFeat.get("use_for_recommendation");
        boolean useRecommendation = optIn == null || ((Number) optIn).intValue() != 0;
        if (!useRecommendation) {
            log.info("User {} opted out of recommendation, returning random movies", userId);
            return getRandomRecommendations(topK, null);
        }

        userFeat.putAll(fetchUserEmotion(userId));

        // 冷启动：系统无训练数据时全走随机
        if (!hasTrainingData()) {
            log.info("Cold start: no training data, using random recommendations");
            return getRandomRecommendations(topK, type);
        }

        // 2. 获取候选电影（按类型过滤）
        List<Map<String, Object>> candidates = fetchCandidates(userId, 200, type);
        if (candidates.isEmpty()) {
            return Map.of("error", "No candidate movies");
        }

        log.info("User {}: {} candidates", userId, candidates.size());

        // 3. 批量获取电影特征
        List<Integer> movieIds = new ArrayList<>();
        for (Map<String, Object> cand : candidates) {
            movieIds.add(((Number) cand.get("movie_id")).intValue());
        }
        Map<Integer, Map<String, Object>> movieCache = fetchMoviesBatch(movieIds);

        // 4. 编码
        String userGenres = Objects.toString(userFeat.getOrDefault("user_favorite_genres", ""), "");
        String userDislikedGenres = Objects.toString(userFeat.getOrDefault("user_disliked_genres", ""), "");
        List<float[]> featureRows = new ArrayList<>();
        for (int mid : movieIds) {
            Map<String, Object> feat = new LinkedHashMap<>(userFeat);
            Map<String, Object> movieFeat = movieCache.getOrDefault(mid, Map.of());
            feat.putAll(movieFeat);

            String mg = Objects.toString(movieFeat.getOrDefault("genre", ""), "");
            feat.put("genre_match_score", computeGenreMatch(userGenres, mg));
            feat.put("genre_dislike_match_score", computeGenreDislikeMatch(userDislikedGenres, mg));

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

        // 6. 从 Top-N 中随机采样 topK，确保每次刷新结果不同
        int poolSize = Math.min(topK * 3, scored.size());
        List<int[]> pool = new ArrayList<>(scored.subList(0, poolSize));
        Collections.shuffle(pool, new Random());
        int resultCount = Math.min(topK, pool.size());

        List<Map<String, Object>> recommendations = new ArrayList<>();
        for (int i = 0; i < resultCount; i++) {
            int mid = pool.get(i)[0];
            int origIdx = pool.get(i)[1];
            Map<String, Object> movie = movieCache.getOrDefault(mid, Map.of());

            Object titleObj = movie.get("title");
            String title = titleObj != null ? titleObj.toString() : "Movie #" + mid;

            Map<String, Object> item = new LinkedHashMap<>();
            item.put("movie_id", mid);
            item.put("predicted_rating", Math.round(scores[origIdx] * 100.0) / 100.0);
            item.put("title", title);
            item.put("movie_tags", movie.getOrDefault("movie_tags", ""));
            recommendations.add(item);
        }

        return Map.of("user_id", userId, "top_k", topK, "recommendations", recommendations);
    }

    /**
     * 获取推理服务是否健康.
     */
    public boolean isHealthy() {
        return inference.isHealthy();
    }

    /**
     * 随机推荐（当用户关闭推荐数据使用时）
     */
    private Map<String, Object> getRandomRecommendations(int topK, String type) {
        if (type == null || type.isEmpty()) {
            return buildRandomResult(topK, jdbc.queryForList(
                "SELECT id, title, movie_tags FROM Movie ORDER BY RAND() LIMIT ?", topK));
        }
        if ("动画".equals(type)) {
            String sql = "SELECT id, title, movie_tags FROM Movie WHERE genre LIKE '%动画%' ORDER BY RAND() LIMIT ?";
            return buildRandomResult(topK, jdbc.queryForList(sql, topK));
        }
        if ("电视剧".equals(type)) {
            String sql = "SELECT id, title, movie_tags FROM Movie WHERE main_type = '电视剧' AND genre NOT LIKE '%动画%' ORDER BY RAND() LIMIT ?";
            return buildRandomResult(topK, jdbc.queryForList(sql, topK));
        }
        // 电影：不是动画也不是电视剧
        String sql = "SELECT id, title, movie_tags FROM Movie WHERE genre NOT LIKE '%动画%' AND main_type != '电视剧' ORDER BY RAND() LIMIT ?";
        return buildRandomResult(topK, jdbc.queryForList(sql, topK));
    }

    private Map<String, Object> buildRandomResult(int topK, List<Map<String, Object>> rows) {
        List<Map<String, Object>> items = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("movie_id", row.get("id"));
            item.put("predicted_rating", 3.0);
            item.put("title", row.getOrDefault("title", "Unknown"));
            item.put("movie_tags", row.getOrDefault("movie_tags", ""));
            items.add(item);
        }
        return Map.of("user_id", -1, "top_k", topK,
                      "recommendations", items,
                      "mode", "random");
    }

    /**
     * 计算用户偏好题材与电影题材的重合数（冷启动关键信号）
     */
    private static int computeGenreMatch(String userGenres, String movieGenre) {
        if (userGenres == null || userGenres.isEmpty() || movieGenre == null || movieGenre.isEmpty()) {
            return 0;
        }
        Set<String> userSet = new HashSet<>();
        for (String g : userGenres.split("[/,、]")) {
            String trimmed = g.trim();
            if (!trimmed.isEmpty()) {
                userSet.add(trimmed);
            }
        }
        int match = 0;
        for (String g : movieGenre.split("[/,、]")) {
            if (userSet.contains(g.trim())) {
                match++;
            }
        }
        return match;
    }

    /**
     * 计算用户不喜欢的题材与电影题材的重合数（负向惩罚信号）
     */
    private static int computeGenreDislikeMatch(String userDislikedGenres, String movieGenre) {
        if (userDislikedGenres == null || userDislikedGenres.isEmpty() || movieGenre == null || movieGenre.isEmpty()) {
            return 0;
        }
        Set<String> dislikeSet = new HashSet<>();
        for (String g : userDislikedGenres.split("[/,、]")) {
            String trimmed = g.trim();
            if (!trimmed.isEmpty()) {
                dislikeSet.add(trimmed);
            }
        }
        int match = 0;
        for (String g : movieGenre.split("[/,、]")) {
            if (dislikeSet.contains(g.trim())) {
                match++;
            }
        }
        return -match;
    }

    // ---- DB queries ----

    private Map<String, Object> fetchUser(int userId) {
        String sql = """
            SELECT u.id AS user_id,
                   COALESCE(AVG(mc.rating), 3.0) AS user_avg_rating,
                   COUNT(DISTINCT mc.id) AS user_comment_count,
                   COUNT(DISTINCT ufa.actor_id) AS user_fav_actor_count,
                   COUNT(DISTINCT ufr.anime_character_id) AS user_fav_role_count,
                   COUNT(DISTINCT ufm.movie_id) AS user_fav_movie_count,
                   COALESCE(u.favorite_genres, '') AS user_favorite_genres,
                   COALESCE(u.disliked_genres, '') AS user_disliked_genres,
                   COALESCE(u.use_for_recommendation, TRUE) AS use_for_recommendation
            FROM User u
            LEFT JOIN movie_comment mc ON mc.user_id = u.id AND mc.is_blocked = FALSE
            LEFT JOIN UserFavoriteActor ufa ON ufa.user_id = u.id
            LEFT JOIN UserFavoriteAnimeCharacter ufr ON ufr.user_id = u.id
            LEFT JOIN UserFavoriteMovie ufm ON ufm.user_id = u.id
            WHERE u.id = ?
            GROUP BY u.id, u.favorite_genres, u.disliked_genres
        """;
        List<Map<String, Object>> rows = jdbc.queryForList(sql, userId);
        return rows.isEmpty() ? Map.of() : rows.get(0);
    }

    /**
     * 重构 SQL 使得其在 strict ONLY_FULL_GROUP_BY 模式下能够高效且无语法异常运行
     */
    private Map<String, Object> fetchUserEmotion(int userId) {
        String sql = """
            SELECT
                (SELECT COUNT(DISTINCT cet.id)
                 FROM movie_comment mc2
                 JOIN CommentEmotionTag cet ON cet.comment_id = mc2.id
                 WHERE mc2.user_id = ?) AS user_emotion_tag_count,
                COALESCE(
                    (SELECT cet2.emotion_category
                     FROM movie_comment mc3
                     JOIN CommentEmotionTag cet2 ON cet2.comment_id = mc3.id
                     WHERE mc3.user_id = ? AND cet2.comment_type = 'movie'
                     GROUP BY cet2.emotion_category
                     ORDER BY COUNT(*) DESC LIMIT 1),
                    'unknown'
                ) AS user_top_emotion_tag,
                COALESCE(
                    (SELECT cet3.sentiment
                     FROM movie_comment mc4
                     JOIN CommentEmotionTag cet3 ON cet3.comment_id = mc4.id
                     WHERE mc4.user_id = ? AND cet3.sentiment IS NOT NULL
                     GROUP BY cet3.sentiment
                     ORDER BY COUNT(*) DESC LIMIT 1),
                    'neutral'
                ) AS user_sentiment
        """;
        // 注意需要传入 3 个位置占位符对应 userId
        List<Map<String, Object>> rows = jdbc.queryForList(sql, userId, userId, userId);
        return rows.isEmpty() ? Map.of("user_emotion_tag_count", 0,
                "user_top_emotion_tag", "unknown", "user_sentiment", "neutral") : rows.get(0);
    }

    private List<Map<String, Object>> fetchCandidates(int userId, int limit, String type) {
        String typeFilter = "";
        if (type != null && !type.isEmpty()) {
            if ("动画".equals(type)) {
                typeFilter = " AND m.genre LIKE '%动画%'";
            } else if ("电视剧".equals(type)) {
                typeFilter = " AND m.main_type = '电视剧' AND m.genre NOT LIKE '%动画%'";
            } else {
                typeFilter = " AND m.genre NOT LIKE '%动画%' AND m.main_type != '电视剧'";
            }
        }
        String sql = """
            SELECT m.id AS movie_id FROM Movie m
            WHERE m.id NOT IN (
                SELECT movie_id FROM UserRateMovie WHERE user_id = ? AND isBlocked = FALSE
                UNION
                SELECT movie_id FROM movie_comment WHERE user_id = ? AND is_blocked = FALSE
            )
            """ + typeFilter + """
            ORDER BY RAND()
            LIMIT ?
        """;
        return jdbc.queryForList(sql, userId, userId, limit);
    }

    private Map<Integer, Map<String, Object>> fetchMoviesBatch(List<Integer> movieIds) {
        if (movieIds.isEmpty()) return Map.of();
        StringBuilder placeholders = new StringBuilder();
        List<Object> params = new ArrayList<>();
        for (int i = 0; i < movieIds.size(); i++) {
            if (i > 0) placeholders.append(',');
            placeholders.append('?');
            params.add(movieIds.get(i));
        }
        String sql = "SELECT m.id AS movie_id, m.title, m.genre, m.main_type, m.language, " +
                     "m.director, m.country_region, m.runtime, " +
                     "COALESCE(m.movie_tags, '') AS movie_tags, " +
                     "COALESCE(AVG(mc.rating), 3.0) AS movie_avg_rating, " +
                     "COUNT(DISTINCT mc.id) AS movie_comment_count, " +
                     "COUNT(DISTINCT ufm.user_id) AS movie_fav_count " +
                     "FROM Movie m " +
                     "LEFT JOIN movie_comment mc ON mc.movie_id = m.id AND mc.is_blocked = FALSE " +
                     "LEFT JOIN UserFavoriteMovie ufm ON ufm.movie_id = m.id " +
                     "WHERE m.id IN (" + placeholders + ") " +
                     "GROUP BY m.id";
        List<Map<String, Object>> rows = jdbc.queryForList(sql, params.toArray());
        Map<Integer, Map<String, Object>> result = new LinkedHashMap<>();
        for (Map<String, Object> row : rows) {
            result.put(((Number) row.get("movie_id")).intValue(), row);
        }
        return result;
    }
}