package top.movie.recommendation.portalmodule.service;

import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import top.movie.recommendation.portalmodule.dto.ChangePasswordRequest;
import top.movie.recommendation.portalmodule.dto.FavoriteIdsRequest;
import top.movie.recommendation.portalmodule.dto.PublicUserProfile;
import top.movie.recommendation.portalmodule.dto.UserHomepageResponse;
import top.movie.recommendation.portalmodule.dto.UserMovieListRequest;
import top.movie.recommendation.portalmodule.dto.UserMovieListItemRequest;
import top.movie.recommendation.portalmodule.dto.UserMovieListItemResponse;
import top.movie.recommendation.portalmodule.dto.UserMovieListResponse;
import top.movie.recommendation.portalmodule.dto.UserMovieListItemUpdateRequest;
import top.movie.recommendation.portalmodule.dto.UserPreferenceRequest;
import top.movie.recommendation.portalmodule.dto.UserPreferenceResponse;
import top.movie.recommendation.portalmodule.dto.UserProfile;
import top.movie.recommendation.portalmodule.dto.UserSettingsRequest;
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
import top.movie.recommendation.portalmodule.mapper.UserMapper;
import top.movie.recommendation.portalmodule.mapper.UserMovieListMapper;
import top.movie.recommendation.portalmodule.mapper.UserMovieListItemMapper;
import top.movie.recommendation.portalmodule.model.Actor;
import top.movie.recommendation.portalmodule.model.AnimeCharacter;
import top.movie.recommendation.portalmodule.model.Movie;
import top.movie.recommendation.portalmodule.model.UserCosplayRole;
import top.movie.recommendation.portalmodule.model.UserCustomAnimeCharacter;
import top.movie.recommendation.portalmodule.model.UserCustomMovie;
import top.movie.recommendation.portalmodule.model.User;
import top.movie.recommendation.portalmodule.model.UserFavoriteLanguage;
import top.movie.recommendation.portalmodule.model.UserMovieList;
import top.movie.recommendation.portalmodule.model.UserMovieListItem;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class UserService {

    private final UserMapper userMapper;
    private final MovieMapper movieMapper;
    private final AnimeCharacterMapper animeCharacterMapper;
    private final ActorMapper actorMapper;
    private final UserFavoriteMovieMapper userFavoriteMovieMapper;
    private final UserFavoriteAnimeCharacterMapper userFavoriteAnimeCharacterMapper;
    private final UserFavoriteActorMapper userFavoriteActorMapper;
    private final UserFavoriteLanguageMapper userFavoriteLanguageMapper;
    private final UserCosplayRoleMapper userCosplayRoleMapper;
    private final UserCustomAnimeCharacterMapper userCustomAnimeCharacterMapper;
    private final UserCustomMovieMapper userCustomMovieMapper;
    private final UserMovieListMapper userMovieListMapper;
    private final UserMovieListItemMapper userMovieListItemMapper;
    private final PasswordEncoder passwordEncoder;
    private final UserSessionService userSessionService;
    private final Object movieListSchemaLock = new Object();
    private volatile boolean movieListSchemaReady = false;

    public UserProfile currentUser(String authorization) {
        return UserProfile.from(userSessionService.resolveActiveUser(authorization));
    }

    @Transactional
    public UserProfile updateSettings(String authorization, UserSettingsRequest request) {
        User user = userSessionService.resolveActiveUser(authorization);

        // Check username uniqueness if being changed
        if (request.username() != null && !request.username().trim().equals(user.getUsername())) {
            String newUsername = request.username().trim();
            if (userMapper.countActiveByUsername(newUsername) > 0) {
                throw PortalExceptions.conflict("用户名已被占用");
            }
        }

        // Check email uniqueness if being changed
        if (request.email() != null && !request.email().trim().equals(user.getEmail())) {
            String newEmail = request.email().trim();
            if (userMapper.countActiveByEmail(newEmail) > 0) {
                throw PortalExceptions.conflict("邮箱已被占用");
            }
        }

        applySettings(user, request);
        userMapper.updateProfile(user);
        return UserProfile.from(user);
    }

    @Transactional
    public void changePassword(String authorization, ChangePasswordRequest request) {
        User user = userSessionService.resolveActiveUser(authorization);
        if (!passwordEncoder.matches(request.currentPassword(), user.getPassword())) {
            throw PortalExceptions.unauthorized("原密码不正确");
        }
        if (!request.newPassword().equals(request.confirmPassword())) {
            throw PortalExceptions.badRequest("两次输入的新密码不一致");
        }
        userMapper.updatePassword(user.getId(), passwordEncoder.encode(request.newPassword()));
    }

    @Transactional
    public void updateFavoriteMovies(String authorization, FavoriteIdsRequest request) {
        User user = userSessionService.resolveActiveUser(authorization);
        List<Integer> movieIds = normalizeIds(request);
        if (!movieIds.isEmpty()) {
            validateExisting(movieIds, movieMapper.findExistingIds(movieIds), "部分电影不存在");
        }
        userFavoriteMovieMapper.deleteByUserId(user.getId());
        if (!movieIds.isEmpty()) {
            userFavoriteMovieMapper.insertBatch(user.getId(), movieIds);
        }
    }

    @Transactional
    public void updateFavoriteAnimeCharacters(String authorization, FavoriteIdsRequest request) {
        User user = userSessionService.resolveActiveUser(authorization);
        List<Integer> characterIds = normalizeIds(request);
        if (!characterIds.isEmpty()) {
            validateExisting(characterIds, animeCharacterMapper.findExistingIds(characterIds), "部分角色不存在");
        }
        userFavoriteAnimeCharacterMapper.deleteByUserId(user.getId());
        if (!characterIds.isEmpty()) {
            userFavoriteAnimeCharacterMapper.insertBatch(user.getId(), characterIds);
        }
    }

    @Transactional
    public void updateFavoriteActors(String authorization, FavoriteIdsRequest request) {
        User user = userSessionService.resolveActiveUser(authorization);
        List<Integer> actorIds = normalizeIds(request);
        if (!actorIds.isEmpty()) {
            validateExisting(actorIds, actorMapper.findExistingIds(actorIds), "部分演员不存在");
        }
        userFavoriteActorMapper.deleteByUserId(user.getId());
        if (!actorIds.isEmpty()) {
            userFavoriteActorMapper.insertBatch(user.getId(), actorIds);
        }
    }

    public UserPreferenceResponse preferences(String authorization) {
        User user = userSessionService.resolveActiveUser(authorization);
        return buildPreferences(user.getId());
    }

    @Transactional
    public void updatePreferences(String authorization, UserPreferenceRequest request) {
        User user = userSessionService.resolveActiveUser(authorization);
        List<Integer> actorIds = normalizeIds(request == null ? null : request.favoriteActorIds());
        List<Integer> roleIds = normalizeIds(request == null ? null : request.favoriteRoleIds());
        List<Integer> movieIds = normalizeIds(request == null ? null : request.favoriteMovieIds());
        if (!actorIds.isEmpty()) {
            validateExisting(actorIds, actorMapper.findExistingIds(actorIds), "部分演员不存在");
        }
        if (!roleIds.isEmpty()) {
            validateExisting(roleIds, animeCharacterMapper.findExistingIds(roleIds), "部分角色不存在");
        }
        if (!movieIds.isEmpty()) {
            validateExisting(movieIds, movieMapper.findExistingIds(movieIds), "部分电影不存在");
        }
        userFavoriteActorMapper.deleteByUserId(user.getId());
        userFavoriteAnimeCharacterMapper.deleteByUserId(user.getId());
        userFavoriteMovieMapper.deleteByUserId(user.getId());
        if (!actorIds.isEmpty()) {
            userFavoriteActorMapper.insertBatch(user.getId(), actorIds);
        }
        if (!roleIds.isEmpty()) {
            userFavoriteAnimeCharacterMapper.insertBatch(user.getId(), roleIds);
        }
        if (!movieIds.isEmpty()) {
            userFavoriteMovieMapper.insertBatch(user.getId(), movieIds);
        }

        List<UserFavoriteLanguage> languages = normalizeLanguages(request, user.getId());
        List<UserCosplayRole> cosplayRoles = normalizeCosplayRoles(request, user.getId());
        List<UserCustomAnimeCharacter> customRoles = normalizeCustomRoles(request, user.getId());
        List<UserCustomMovie> customMovies = normalizeCustomMovies(request, user.getId());

        userFavoriteLanguageMapper.deleteByUserId(user.getId());
        userCosplayRoleMapper.deleteByUserId(user.getId());
        userCustomAnimeCharacterMapper.deleteByUserId(user.getId());
        userCustomMovieMapper.deleteByUserId(user.getId());

        if (!languages.isEmpty()) {
            userFavoriteLanguageMapper.insertBatch(user.getId(), languages);
        }
        if (!cosplayRoles.isEmpty()) {
            userCosplayRoleMapper.insertBatch(user.getId(), cosplayRoles);
        }
        if (!customRoles.isEmpty()) {
            userCustomAnimeCharacterMapper.insertBatch(user.getId(), customRoles);
        }
        if (!customMovies.isEmpty()) {
            userCustomMovieMapper.insertBatch(user.getId(), customMovies);
        }
    }

    public UserHomepageResponse publicProfile(Integer userId) {
        User user = userMapper.findActiveById(userId);
        if (user == null) {
            throw PortalExceptions.badRequest("用户不存在");
        }
        return new UserHomepageResponse(
                PublicUserProfile.from(user),
                buildPreferences(user.getId()),
                listMovieListByUserId(user.getId())
        );
    }

    public List<UserMovieListResponse> listMovieList(String authorization) {
        User user = userSessionService.resolveActiveUser(authorization);
        return listMovieListByUserId(user.getId());
    }

    private List<UserMovieListResponse> listMovieListByUserId(Integer userId) {
        ensureMovieListSchemaReady();
        List<UserMovieList> lists = userMovieListMapper.findByUserId(userId);
        List<UserMovieListItem> items = userMovieListItemMapper.findByUserId(userId);
        List<Integer> movieIds = items.stream()
                .map(UserMovieListItem::getMovieId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        Map<Integer, Movie> movieMap = movieIds.isEmpty()
                ? Map.of()
                : movieMapper.findByIds(movieIds).stream()
                .collect(Collectors.toMap(Movie::getId, Function.identity()));
        List<UserMovieListItemResponse> responses = new ArrayList<>();
        for (UserMovieListItem item : items) {
            Movie movie = movieMap.get(item.getMovieId());
            if (movie == null) {
                continue;
            }
            responses.add(new UserMovieListItemResponse(item.getId(), item.getListId(), movie, item.getNote()));
        }
        Map<Integer, List<UserMovieListItemResponse>> grouped = responses.stream()
                .collect(Collectors.groupingBy(UserMovieListItemResponse::listId, LinkedHashMap::new, Collectors.toList()));
        return lists.stream()
                .map(list -> new UserMovieListResponse(
                        list.getId(),
                        list.getName(),
                        grouped.getOrDefault(list.getId(), List.of())
                ))
                .toList();
    }

    @Transactional
    public UserMovieListResponse createMovieList(String authorization, UserMovieListRequest request) {
        User user = userSessionService.resolveActiveUser(authorization);
        ensureMovieListSchemaReady();
        String name = normalizeListName(request == null ? null : request.name());
        if (userMovieListMapper.countByUserAndName(user.getId(), name) > 0) {
            throw PortalExceptions.conflict("片单名称已存在");
        }
        UserMovieList list = new UserMovieList();
        list.setUserId(user.getId());
        list.setName(name);
        userMovieListMapper.insert(list);
        return new UserMovieListResponse(list.getId(), list.getName(), List.of());
    }

    @Transactional
    public void deleteMovieList(String authorization, Integer listId) {
        User user = userSessionService.resolveActiveUser(authorization);
        ensureMovieListSchemaReady();
        if (listId == null) {
            throw PortalExceptions.badRequest("片单不存在");
        }
        UserMovieList list = userMovieListMapper.findByIdAndUserId(listId, user.getId());
        if (list == null) {
            throw PortalExceptions.badRequest("片单不存在");
        }
        userMovieListItemMapper.deleteByListId(listId);
        userMovieListMapper.deleteById(listId, user.getId());
    }

    @Transactional
    public UserMovieListItemResponse addMovieListItem(String authorization, UserMovieListItemRequest request) {
        User user = userSessionService.resolveActiveUser(authorization);
        ensureMovieListSchemaReady();
        if (request == null || request.listId() == null || request.movieId() == null) {
            throw PortalExceptions.badRequest("请选择要加入片单的影视");
        }
        UserMovieList list = userMovieListMapper.findByIdAndUserId(request.listId(), user.getId());
        if (list == null) {
            throw PortalExceptions.badRequest("片单不存在");
        }
        Movie movie = movieMapper.findById(request.movieId());
        if (movie == null) {
            throw PortalExceptions.badRequest("影视不存在");
        }
        if (userMovieListItemMapper.countByListAndMovie(request.listId(), request.movieId()) > 0) {
            throw PortalExceptions.conflict("片单内已包含该影视");
        }
        UserMovieListItem item = new UserMovieListItem();
        item.setListId(request.listId());
        item.setMovieId(request.movieId());
        item.setNote(normalizeNote(request.note()));
        userMovieListItemMapper.insert(item);
        return new UserMovieListItemResponse(item.getId(), item.getListId(), movie, item.getNote());
    }

    @Transactional
    public void updateMovieListItem(String authorization, Integer itemId, UserMovieListItemUpdateRequest request) {
        User user = userSessionService.resolveActiveUser(authorization);
        ensureMovieListSchemaReady();
        if (itemId == null) {
            throw PortalExceptions.badRequest("片单记录不存在");
        }
        String note = request == null ? "" : normalizeNote(request.note());
        int updated = userMovieListItemMapper.updateNote(itemId, user.getId(), note);
        if (updated == 0) {
            throw PortalExceptions.badRequest("片单记录不存在");
        }
    }

    @Transactional
    public void deleteMovieListItem(String authorization, Integer itemId) {
        User user = userSessionService.resolveActiveUser(authorization);
        ensureMovieListSchemaReady();
        if (itemId == null) {
            throw PortalExceptions.badRequest("片单记录不存在");
        }
        int deleted = userMovieListItemMapper.deleteById(itemId, user.getId());
        if (deleted == 0) {
            throw PortalExceptions.badRequest("片单记录不存在");
        }
    }

    private void applySettings(User user, UserSettingsRequest request) {
        if (request.username() != null) {
            user.setUsername(request.username().trim());
        }
        if (request.nickname() != null) {
            String nickname = request.nickname().trim();
            user.setNickname(nickname.isBlank() ? user.getUsername().trim() : nickname);
        }
        if (request.email() != null) {
            user.setEmail(request.email().trim());
        }
        if (request.sex() != null) {
            user.setSex(request.sex());
        }
        if (request.age() != null) {
            user.setAge(request.age());
        }
        if (request.avatar() != null) {
            user.setAvatar(request.avatar().trim());
        }
        if (request.city() != null) {
            user.setCity(request.city().trim());
        }
        if (request.personalSignature() != null) {
            user.setPersonalSignature(request.personalSignature().trim());
        }
        if (request.selfIntroduction() != null) {
            user.setSelfIntroduction(request.selfIntroduction().trim());
        }
        if (request.favoriteGenres() != null) {
            user.setFavoriteGenres(request.favoriteGenres().trim());
        }
        if (request.dislikedGenres() != null) {
            user.setDislikedGenres(request.dislikedGenres().trim());
        }
        if (request.isPublic() != null) {
            user.setIsPublic(request.isPublic());
        }
        if (request.useForRecommendation() != null) {
            user.setUseForRecommendation(request.useForRecommendation());
        }
    }

    private UserPreferenceResponse buildPreferences(Integer userId) {
        List<Actor> favoriteActors = actorMapper.findFavoritesByUserId(userId);
        List<AnimeCharacter> favoriteRoles = animeCharacterMapper.findFavoritesByUserId(userId);
        List<Movie> favoriteMovies = movieMapper.findFavoritesByUserId(userId);
        List<UserFavoriteLanguage> languages = userFavoriteLanguageMapper.findByUserId(userId);
        List<UserCosplayRole> cosplayRoles = userCosplayRoleMapper.findByUserId(userId);
        List<UserCustomAnimeCharacter> customRoles = userCustomAnimeCharacterMapper.findByUserId(userId);
        List<UserCustomMovie> customMovies = userCustomMovieMapper.findByUserId(userId);
        return new UserPreferenceResponse(
                favoriteActors,
                favoriteRoles,
                favoriteMovies,
                languages.stream()
                        .map(item -> new UserPreferenceResponse.LanguageItem(item.getId(), item.getName(), item.getImageUrl()))
                        .toList(),
                cosplayRoles.stream()
                        .map(item -> new UserPreferenceResponse.CosplayRoleItem(item.getId(), item.getName(), item.getSource(), item.getImageUrl()))
                        .toList(),
                customRoles.stream()
                        .map(item -> new UserPreferenceResponse.CustomRoleItem(
                                item.getId(),
                                item.getName(),
                                item.getSource(),
                                item.getSummary(),
                                splitTraits(item.getTraits()),
                                item.getImageUrl()
                        ))
                        .toList(),
                customMovies.stream()
                        .map(item -> new UserPreferenceResponse.CustomMovieItem(
                                item.getId(),
                                item.getTitle(),
                                item.getGenre(),
                                item.getLanguage(),
                                item.getType(),
                                item.getDirector(),
                                item.getSummary(),
                                item.getYear(),
                                item.getImageUrl()
                        ))
                        .toList()
        );
    }

    private List<UserFavoriteLanguage> normalizeLanguages(UserPreferenceRequest request, Integer userId) {
        if (request == null || request.favoriteLanguages() == null) {
            return List.of();
        }
        Map<String, UserFavoriteLanguage> unique = new LinkedHashMap<>();
        for (UserPreferenceRequest.LanguageItem item : request.favoriteLanguages()) {
            if (item == null) {
                continue;
            }
            String name = normalizeText(item.name());
            if (name.isBlank()) {
                continue;
            }
            String key = name.toLowerCase();
            if (unique.containsKey(key)) {
                continue;
            }
            UserFavoriteLanguage language = new UserFavoriteLanguage();
            language.setUserId(userId);
            language.setName(name);
            language.setImageUrl(normalizeText(item.imageUrl()));
            unique.put(key, language);
        }
        return List.copyOf(unique.values());
    }

    private List<UserCosplayRole> normalizeCosplayRoles(UserPreferenceRequest request, Integer userId) {
        if (request == null || request.cosplayRoles() == null) {
            return List.of();
        }
        Map<String, UserCosplayRole> unique = new LinkedHashMap<>();
        for (UserPreferenceRequest.CosplayRoleItem item : request.cosplayRoles()) {
            if (item == null) {
                continue;
            }
            String name = normalizeText(item.name());
            String source = normalizeText(item.source());
            if (name.isBlank() || source.isBlank()) {
                continue;
            }
            String key = (name + "|" + source).toLowerCase();
            if (unique.containsKey(key)) {
                continue;
            }
            UserCosplayRole role = new UserCosplayRole();
            role.setUserId(userId);
            role.setName(name);
            role.setSource(source);
            role.setImageUrl(normalizeText(item.imageUrl()));
            unique.put(key, role);
        }
        return List.copyOf(unique.values());
    }

    private List<UserCustomAnimeCharacter> normalizeCustomRoles(UserPreferenceRequest request, Integer userId) {
        if (request == null || request.customRoles() == null) {
            return List.of();
        }
        Map<String, UserCustomAnimeCharacter> unique = new LinkedHashMap<>();
        for (UserPreferenceRequest.CustomRoleItem item : request.customRoles()) {
            if (item == null) {
                continue;
            }
            String name = normalizeText(item.name());
            String source = normalizeText(item.source());
            if (name.isBlank() || source.isBlank()) {
                continue;
            }
            String key = (name + "|" + source).toLowerCase();
            if (unique.containsKey(key)) {
                continue;
            }
            UserCustomAnimeCharacter role = new UserCustomAnimeCharacter();
            role.setUserId(userId);
            role.setName(name);
            role.setSource(source);
            role.setSummary(normalizeText(item.summary()));
            role.setTraits(joinTraits(normalizeTraits(item.traits())));
            role.setImageUrl(normalizeText(item.imageUrl()));
            unique.put(key, role);
        }
        return List.copyOf(unique.values());
    }

    private List<UserCustomMovie> normalizeCustomMovies(UserPreferenceRequest request, Integer userId) {
        if (request == null || request.customMovies() == null) {
            return List.of();
        }
        Map<String, UserCustomMovie> unique = new LinkedHashMap<>();
        for (UserPreferenceRequest.CustomMovieItem item : request.customMovies()) {
            if (item == null) {
                continue;
            }
            String title = normalizeText(item.title());
            if (title.isBlank()) {
                continue;
            }
            String year = normalizeText(item.year());
            String key = (title + "|" + year).toLowerCase();
            if (unique.containsKey(key)) {
                continue;
            }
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
            unique.put(key, movie);
        }
        return List.copyOf(unique.values());
    }

    private List<String> normalizeTraits(List<String> traits) {
        if (traits == null) {
            return List.of();
        }
        List<String> normalized = new ArrayList<>();
        for (String trait : traits) {
            String value = normalizeText(trait);
            if (!value.isBlank()) {
                normalized.add(value);
            }
        }
        return normalized;
    }

    private List<String> splitTraits(String raw) {
        if (raw == null || raw.isBlank()) {
            return List.of();
        }
        return Arrays.stream(raw.split("[,，]"))
                .map(String::trim)
                .filter(value -> !value.isBlank())
                .toList();
    }

    private String joinTraits(List<String> traits) {
        if (traits == null || traits.isEmpty()) {
            return "";
        }
        return String.join(",", traits);
    }

    private String normalizeNote(String note) {
        return normalizeText(note);
    }

    private String normalizeListName(String name) {
        String normalized = normalizeText(name);
        if (normalized.isBlank()) {
            throw PortalExceptions.badRequest("片单名称不能为空");
        }
        if (normalized.length() > 100) {
            throw PortalExceptions.badRequest("片单名称长度不能超过 100");
        }
        return normalized;
    }

    private String normalizeText(String value) {
        if (value == null) {
            return "";
        }
        return value.trim();
    }

    private List<Integer> normalizeIds(FavoriteIdsRequest request) {
        return normalizeIds(request == null ? null : request.ids());
    }

    private List<Integer> normalizeIds(List<Integer> ids) {
        if (ids == null) {
            return List.of();
        }
        Set<Integer> uniqueIds = new LinkedHashSet<>();
        ids.stream()
                .filter(Objects::nonNull)
                .forEach(uniqueIds::add);
        return List.copyOf(uniqueIds);
    }

    private void validateExisting(List<Integer> requested, List<Integer> existing, String message) {
        if (requested.isEmpty()) {
            return;
        }
        Set<Integer> existingSet = new LinkedHashSet<>(existing);
        if (!existingSet.containsAll(requested)) {
            throw PortalExceptions.badRequest(message);
        }
    }

    private void ensureMovieListSchemaReady() {
        if (movieListSchemaReady) {
            return;
        }
        synchronized (movieListSchemaLock) {
            if (movieListSchemaReady) {
                return;
            }
            if (userMovieListMapper.hasMovieListTable() == 0) {
                userMovieListMapper.createMovieListTableIfMissing();
            }
            if (userMovieListItemMapper.hasListIdColumn() == 0) {
                userMovieListItemMapper.addListIdColumn();
            }
            if (userMovieListItemMapper.hasLegacyUserIdColumn() > 0) {
                userMovieListItemMapper.seedDefaultListsFromLegacyItems();
                userMovieListItemMapper.backfillListIdFromLegacyUserId();
                userMovieListItemMapper.makeLegacyUserIdColumnNullable();
            }
            if (userMovieListItemMapper.hasListMovieUniqueIndex() == 0) {
                userMovieListItemMapper.createListMovieUniqueIndex();
            }
            movieListSchemaReady = true;
        }
    }

    /**
     * 级联删除用户：先删所有关联数据，再软删除 User.
     */
    @Transactional
    public void deactivateUser(String authorization) {
        User user = userSessionService.resolveActiveUser(authorization);
        int userId = user.getId();

        // 收藏
        userFavoriteMovieMapper.deleteByUserId(userId);
        userFavoriteActorMapper.deleteByUserId(userId);
        userFavoriteAnimeCharacterMapper.deleteByUserId(userId);
        userFavoriteLanguageMapper.deleteByUserId(userId);
        userCosplayRoleMapper.deleteByUserId(userId);

        // 自定义内容
        userCustomAnimeCharacterMapper.deleteByUserId(userId);
        userCustomMovieMapper.deleteByUserId(userId);

        // 片单项 & 片单
        userMovieListItemMapper.deleteByUserId(userId);
        userMovieListMapper.deleteByUserId(userId);

        // 软删除用户
        user.setIsDeleted(true);
        userMapper.updateProfile(user);
    }
}
