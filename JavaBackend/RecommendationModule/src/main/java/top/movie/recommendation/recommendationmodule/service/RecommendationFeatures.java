package top.movie.recommendation.recommendationmodule.service;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/** 每个请求复用一份用户特征，每部候选影片生成独立的编码输入。 */
final class RecommendationFeatures {

    private static final Pattern GENRE_SEPARATOR = Pattern.compile("[/,、，]");

    private final Map<String, Object> user;
    private final Set<String> favorites;
    private final Set<String> dislikes;

    RecommendationFeatures(Map<String, Object> profile, Map<String, Object> emotions) {
        user = new HashMap<>(profile);
        user.putAll(emotions);
        favorites = genres(user.get("user_favorite_genres"));
        dislikes = genres(user.get("user_disliked_genres"));
    }

    /** 与训练脚本一致，题材去重后计算交集大小，厌恶题材的命中数取负值。 */
    Map<String, Object> forMovie(Map<String, Object> movie) {
        Map<String, Object> features = new HashMap<>(user);
        features.putAll(movie);
        Set<String> genres = genres(movie.get("genre"));
        features.put("genre_match_score", matches(genres, favorites));
        features.put("genre_dislike_match_score", -matches(genres, dislikes));
        return features;
    }

    private static Set<String> genres(Object value) {
        return GENRE_SEPARATOR.splitAsStream(Objects.toString(value, ""))
                .map(String::strip)
                .filter(genre -> !genre.isEmpty())
                .collect(Collectors.toSet());
    }

    private static int matches(Set<String> genres, Set<String> preferences) {
        return (int) genres.stream().filter(preferences::contains).count();
    }
}
