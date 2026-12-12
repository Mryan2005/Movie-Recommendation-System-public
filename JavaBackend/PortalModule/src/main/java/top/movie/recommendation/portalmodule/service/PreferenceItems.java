package top.movie.recommendation.portalmodule.service;

import top.movie.recommendation.portalmodule.dto.UserPreferenceRequest;
import top.movie.recommendation.portalmodule.model.UserCosplayRole;
import top.movie.recommendation.portalmodule.model.UserCustomAnimeCharacter;
import top.movie.recommendation.portalmodule.model.UserCustomMovie;
import top.movie.recommendation.portalmodule.model.UserFavoriteLanguage;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

/** 对各类自定义偏好执行相同的清洗和去重规则，保留用户最先填写的有效条目。 */
record PreferenceItems(List<UserFavoriteLanguage> languages, List<UserCosplayRole> cosplayRoles,
                       List<UserCustomAnimeCharacter> customRoles, List<UserCustomMovie> customMovies) {

    static PreferenceItems from(UserPreferenceRequest request, Integer userId) {
        if (request == null) {
            return new PreferenceItems(List.of(), List.of(), List.of(), List.of());
        }
        return new PreferenceItems(
                distinct(request.favoriteLanguages(), item -> language(item, userId), UserFavoriteLanguage::getName),
                distinct(request.cosplayRoles(), item -> cosplayRole(item, userId),
                        role -> role.getName() + "|" + role.getSource()),
                distinct(request.customRoles(), item -> customRole(item, userId),
                        role -> role.getName() + "|" + role.getSource()),
                distinct(request.customMovies(), item -> customMovie(item, userId),
                        movie -> movie.getTitle() + "|" + movie.getYear()));
    }

    private static <I, T> List<T> distinct(List<I> input, Function<I, T> normalize, Function<T, String> key) {
        if (input == null) {
            return List.of();
        }
        Map<String, T> unique = new LinkedHashMap<>();
        for (I item : input) {
            if (item == null) {
                continue;
            }
            T value = normalize.apply(item);
            if (value != null) {
                unique.putIfAbsent(key.apply(value).toLowerCase(), value);
            }
        }
        return List.copyOf(unique.values());
    }

    private static UserFavoriteLanguage language(UserPreferenceRequest.LanguageItem item, Integer userId) {
        String name = normalizeText(item.name());
        if (name.isBlank()) {
            return null;
        }
        UserFavoriteLanguage language = new UserFavoriteLanguage();
        language.setUserId(userId);
        language.setName(name);
        language.setImageUrl(normalizeText(item.imageUrl()));
        return language;
    }

    private static UserCosplayRole cosplayRole(UserPreferenceRequest.CosplayRoleItem item, Integer userId) {
        String name = normalizeText(item.name());
        String source = normalizeText(item.source());
        if (name.isBlank() || source.isBlank()) {
            return null;
        }
        UserCosplayRole role = new UserCosplayRole();
        role.setUserId(userId);
        role.setName(name);
        role.setSource(source);
        role.setImageUrl(normalizeText(item.imageUrl()));
        return role;
    }

    private static UserCustomAnimeCharacter customRole(UserPreferenceRequest.CustomRoleItem item, Integer userId) {
        String name = normalizeText(item.name());
        String source = normalizeText(item.source());
        if (name.isBlank() || source.isBlank()) {
            return null;
        }
        UserCustomAnimeCharacter role = new UserCustomAnimeCharacter();
        role.setUserId(userId);
        role.setName(name);
        role.setSource(source);
        role.setSummary(normalizeText(item.summary()));
        role.setTraits(joinTraits(item.traits()));
        role.setImageUrl(normalizeText(item.imageUrl()));
        return role;
    }

    private static UserCustomMovie customMovie(UserPreferenceRequest.CustomMovieItem item, Integer userId) {
        String title = normalizeText(item.title());
        if (title.isBlank()) {
            return null;
        }
        String year = normalizeText(item.year());
        UserCustomMovie movie = new UserCustomMovie();
        movie.setUserId(userId);
        movie.setTitle(title);
        movie.setGenre(normalizeText(item.genre()));
        movie.setLanguage(normalizeText(item.language()));
        movie.setType(normalizeText(item.type()));
        movie.setDirector(normalizeText(item.director()));
        movie.setSummary(normalizeText(item.summary()));
        movie.setYear(year);
        movie.setImageUrl(normalizeText(item.imageUrl()));
        return movie;
    }

    static List<String> splitTraits(String raw) {
        if (raw == null || raw.isBlank()) {
            return List.of();
        }
        return Arrays.stream(raw.split("[,，]"))
                .map(String::trim)
                .filter(value -> !value.isBlank())
                .toList();
    }

    private static String joinTraits(List<String> traits) {
        if (traits == null) {
            return "";
        }
        return traits.stream().map(PreferenceItems::normalizeText)
                .filter(value -> !value.isBlank())
                .collect(Collectors.joining(","));
    }

    private static String normalizeText(String value) {
        return Objects.toString(value, "").trim();
    }
}
