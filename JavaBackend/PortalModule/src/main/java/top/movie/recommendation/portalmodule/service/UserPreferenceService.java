package top.movie.recommendation.portalmodule.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import top.movie.recommendation.portalmodule.dto.FavoriteIdsRequest;
import top.movie.recommendation.portalmodule.dto.UserPreferenceRequest;
import top.movie.recommendation.portalmodule.dto.UserPreferenceResponse;
import top.movie.recommendation.portalmodule.exception.PortalExceptions;
import top.movie.recommendation.portalmodule.mapper.ActorMapper;
import top.movie.recommendation.portalmodule.mapper.AnimeCharacterMapper;
import top.movie.recommendation.portalmodule.mapper.MovieMapper;
import top.movie.recommendation.portalmodule.mapper.UserCosplayRoleMapper;
import top.movie.recommendation.portalmodule.mapper.UserCustomAnimeCharacterMapper;
import top.movie.recommendation.portalmodule.mapper.UserCustomMovieMapper;
import top.movie.recommendation.portalmodule.mapper.UserFavoriteActorMapper;
import top.movie.recommendation.portalmodule.mapper.UserFavoriteAnimeCharacterMapper;
import top.movie.recommendation.portalmodule.mapper.UserFavoriteLanguageMapper;
import top.movie.recommendation.portalmodule.mapper.UserFavoriteMovieMapper;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;

/** 将收藏 ID 和自定义偏好作为一组替换。所有写操作均由 UserService 开启事务。 */
@Service
@RequiredArgsConstructor
class UserPreferenceService {

    private final MovieMapper movieMapper;
    private final AnimeCharacterMapper animeCharacterMapper;
    private final ActorMapper actorMapper;
    private final UserFavoriteMovieMapper favoriteMovies;
    private final UserFavoriteAnimeCharacterMapper favoriteRoles;
    private final UserFavoriteActorMapper favoriteActors;
    private final UserFavoriteLanguageMapper languages;
    private final UserCosplayRoleMapper cosplayRoles;
    private final UserCustomAnimeCharacterMapper customRoles;
    private final UserCustomMovieMapper customMovies;

    void updateFavoriteMovies(Integer userId, FavoriteIdsRequest request) {
        replace(userId, movies(request == null ? null : request.ids()));
    }

    void updateFavoriteAnimeCharacters(Integer userId, FavoriteIdsRequest request) {
        replace(userId, roles(request == null ? null : request.ids()));
    }

    void updateFavoriteActors(Integer userId, FavoriteIdsRequest request) {
        replace(userId, actors(request == null ? null : request.ids()));
    }

    void updatePreferences(Integer userId, UserPreferenceRequest request) {
        replace(userId,
                actors(request == null ? null : request.favoriteActorIds()),
                roles(request == null ? null : request.favoriteRoleIds()),
                movies(request == null ? null : request.favoriteMovieIds()));

        var items = PreferenceItems.from(request, userId);
        replace(userId,
                new Batch<>(items.languages(), languages::deleteByUserId, languages::insertBatch),
                new Batch<>(items.cosplayRoles(), cosplayRoles::deleteByUserId, cosplayRoles::insertBatch),
                new Batch<>(items.customRoles(), customRoles::deleteByUserId, customRoles::insertBatch),
                new Batch<>(items.customMovies(), customMovies::deleteByUserId, customMovies::insertBatch));
    }

    void deleteByUserId(Integer userId) {
        favoriteMovies.deleteByUserId(userId);
        favoriteActors.deleteByUserId(userId);
        favoriteRoles.deleteByUserId(userId);
        languages.deleteByUserId(userId);
        cosplayRoles.deleteByUserId(userId);
        customRoles.deleteByUserId(userId);
        customMovies.deleteByUserId(userId);
    }

    UserPreferenceResponse findByUserId(Integer userId) {
        return new UserPreferenceResponse(
                actorMapper.findFavoritesByUserId(userId),
                animeCharacterMapper.findFavoritesByUserId(userId),
                movieMapper.findFavoritesByUserId(userId),
                languages.findByUserId(userId).stream()
                        .map(item -> new UserPreferenceResponse.LanguageItem(
                                item.getId(), item.getName(), item.getImageUrl()))
                        .toList(),
                cosplayRoles.findByUserId(userId).stream()
                        .map(item -> new UserPreferenceResponse.CosplayRoleItem(
                                item.getId(), item.getName(), item.getSource(), item.getImageUrl()))
                        .toList(),
                customRoles.findByUserId(userId).stream()
                        .map(item -> new UserPreferenceResponse.CustomRoleItem(
                                item.getId(), item.getName(), item.getSource(), item.getSummary(),
                                PreferenceItems.splitTraits(item.getTraits()), item.getImageUrl()))
                        .toList(),
                customMovies.findByUserId(userId).stream()
                        .map(item -> new UserPreferenceResponse.CustomMovieItem(
                                item.getId(), item.getTitle(), item.getGenre(), item.getLanguage(), item.getType(),
                                item.getDirector(), item.getSummary(), item.getYear(), item.getImageUrl()))
                        .toList()
        );
    }

    private Batch<Integer> movies(List<Integer> ids) {
        return new Batch<>(validateIds(ids, movieMapper::findExistingIds, "部分电影不存在"),
                favoriteMovies::deleteByUserId, favoriteMovies::insertBatch);
    }

    private Batch<Integer> roles(List<Integer> ids) {
        return new Batch<>(validateIds(ids, animeCharacterMapper::findExistingIds, "部分角色不存在"),
                favoriteRoles::deleteByUserId, favoriteRoles::insertBatch);
    }

    private Batch<Integer> actors(List<Integer> ids) {
        return new Batch<>(validateIds(ids, actorMapper::findExistingIds, "部分演员不存在"),
                favoriteActors::deleteByUserId, favoriteActors::insertBatch);
    }

    private List<Integer> validateIds(List<Integer> ids, Function<List<Integer>, List<Integer>> findExisting,
                                      String message) {
        if (ids == null) {
            return List.of();
        }
        List<Integer> requested = ids.stream().filter(Objects::nonNull).distinct().toList();
        if (!requested.isEmpty() && !new HashSet<>(findExisting.apply(requested)).containsAll(requested)) {
            throw PortalExceptions.badRequest(message);
        }
        return requested;
    }

    /** 先完成整组校验，再清空旧数据。空集合仅清空，避免生成无数据的批量插入。 */
    private void replace(Integer userId, Batch<?>... batches) {
        for (Batch<?> batch : batches) {
            batch.clear().accept(userId);
        }
        for (Batch<?> batch : batches) {
            batch.insertIfPresent(userId);
        }
    }

    private record Batch<T>(List<T> values, Consumer<Integer> clear, BiConsumer<Integer, List<T>> insert) {
        void insertIfPresent(Integer userId) {
            if (!values.isEmpty()) {
                insert.accept(userId, values);
            }
        }
    }
}
