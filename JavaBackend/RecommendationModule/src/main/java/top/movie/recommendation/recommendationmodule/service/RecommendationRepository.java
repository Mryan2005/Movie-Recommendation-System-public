package top.movie.recommendation.recommendationmodule.service;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/** 与训练脚本共享字段名的在线特征查询。 */
@Repository
class RecommendationRepository {

    private static final String ELIGIBLE_USERS = """
            WITH eligible_users AS (
                SELECT id FROM `User` WHERE isDeleted = FALSE AND use_for_recommendation = TRUE
            )
            """;

    private final JdbcTemplate jdbc;

    RecommendationRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** 直接在 MySQL 中判断开关，兼容 JDBC 返回 Boolean 或整数的情况。 */
    Optional<Map<String, Object>> findOptedInUser(int userId) {
        String sql = """
                SELECT u.id AS user_id,
                       COALESCE(u.favorite_genres, '') AS user_favorite_genres,
                       COALESCE(u.disliked_genres, '') AS user_disliked_genres,
                       COALESCE(AVG(mc.rating), 3.0) AS user_avg_rating,
                       COUNT(mc.id) AS user_comment_count,
                       (SELECT COUNT(*) FROM `UserFavoriteActor` WHERE user_id = u.id) AS user_fav_actor_count,
                       (SELECT COUNT(*) FROM `UserFavoriteAnimeCharacter` WHERE user_id = u.id) AS user_fav_role_count,
                       (SELECT COUNT(*) FROM `UserFavoriteMovie` WHERE user_id = u.id) AS user_fav_movie_count
                FROM `User` u
                LEFT JOIN `movie_comment` mc ON mc.user_id = u.id AND mc.is_blocked = FALSE
                WHERE u.id = ? AND u.isDeleted = FALSE AND u.use_for_recommendation = TRUE
                GROUP BY u.id
                """;
        return jdbc.queryForList(sql, userId).stream().findFirst();
    }

    /** 评分与影评均可提供训练样本，每次探测只需找到首条可用记录。 */
    boolean hasTrainingData() {
        String sql = ELIGIBLE_USERS + """
                SELECT EXISTS(
                    SELECT 1 FROM `UserRateMovie` r JOIN eligible_users u ON u.id = r.user_id
                    WHERE r.isBlocked = FALSE
                ) OR EXISTS(
                    SELECT 1 FROM `movie_comment` mc JOIN eligible_users u ON u.id = mc.user_id
                    WHERE mc.is_blocked = FALSE
                )
                """;
        return Boolean.TRUE.equals(jdbc.queryForObject(sql, Boolean.class));
    }

    Map<String, Object> findEmotions(int userId) {
        String sql = """
                WITH user_tags AS (
                    SELECT tag.emotion_category, tag.sentiment
                    FROM `movie_comment` mc
                    JOIN `CommentEmotionTag` tag ON tag.comment_id = mc.id AND tag.comment_type = 'movie'
                    WHERE mc.user_id = ? AND mc.is_blocked = FALSE
                )
                SELECT COUNT(*) AS user_emotion_tag_count,
                       COALESCE((SELECT emotion_category FROM user_tags
                                 GROUP BY emotion_category
                                 ORDER BY COUNT(*) DESC, emotion_category ASC LIMIT 1), 'unknown') AS user_top_emotion_tag,
                       COALESCE((SELECT sentiment FROM user_tags
                                 WHERE sentiment IS NOT NULL
                                 GROUP BY sentiment
                                 ORDER BY COUNT(*) DESC, sentiment ASC LIMIT 1), 'neutral') AS user_sentiment
                FROM user_tags
                """;
        return jdbc.queryForMap(sql, userId);
    }

    /** 先抽取未交互影片，再只为样本计算特征。独立统计收藏，避免与评论交叉放大。 */
    List<Map<String, Object>> findCandidates(int userId, String type, int limit) {
        String sql = ELIGIBLE_USERS + """
                SELECT m.id AS movie_id, m.title, m.genre, m.main_type, m.language,
                       m.director, m.country_region, m.runtime, COALESCE(m.movie_tags, '') AS movie_tags,
                       COALESCE(AVG(mc.rating), 3.0) AS movie_avg_rating,
                       COUNT(mc.id) AS movie_comment_count,
                       (SELECT COUNT(*) FROM `UserFavoriteMovie` f
                        JOIN eligible_users u ON u.id = f.user_id
                        WHERE f.movie_id = m.id) AS movie_fav_count
                FROM (
                    SELECT m.id, RAND() AS sample_order
                    FROM `Movie` m
                    WHERE %s
                      AND NOT EXISTS (
                          SELECT 1 FROM `UserRateMovie` r
                          WHERE r.user_id = ? AND r.movie_id = m.id AND r.isBlocked = FALSE
                      )
                      AND NOT EXISTS (
                          SELECT 1 FROM `movie_comment` c
                          WHERE c.user_id = ? AND c.movie_id = m.id AND c.is_blocked = FALSE
                      )
                    ORDER BY sample_order LIMIT ?
                ) candidates
                JOIN `Movie` m ON m.id = candidates.id
                LEFT JOIN (
                    SELECT c.id, c.movie_id, c.rating
                    FROM `movie_comment` c JOIN eligible_users u ON u.id = c.user_id
                    WHERE c.is_blocked = FALSE
                ) mc ON mc.movie_id = m.id
                GROUP BY m.id, candidates.sample_order
                ORDER BY candidates.sample_order
                """.formatted(typeFilter(type));
        return jdbc.queryForList(sql, userId, userId, limit);
    }

    List<Map<String, Object>> findRandomMovies(String type, int limit) {
        String sql = """
                SELECT m.id AS movie_id, m.title, COALESCE(m.movie_tags, '') AS movie_tags
                FROM `Movie` m
                WHERE %s
                ORDER BY RAND() LIMIT ?
                """.formatted(typeFilter(type));
        return jdbc.queryForList(sql, limit);
    }

    /** 动画优先于主类型。SQL 只拼接固定条件，未指定类型时不筛选。 */
    private static String typeFilter(String type) {
        if (type == null || type.isEmpty()) {
            return "TRUE";
        }
        return switch (type) {
            case "动画" -> "m.genre LIKE '%动画%'";
            case "电视剧" -> "m.main_type = '电视剧' AND m.genre NOT LIKE '%动画%'";
            default -> "m.main_type <> '电视剧' AND m.genre NOT LIKE '%动画%'";
        };
    }
}
