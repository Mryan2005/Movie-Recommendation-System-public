package top.movie.recommendation.portalmodule.service;

import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import top.movie.recommendation.portalmodule.dto.ChangePasswordRequest;
import top.movie.recommendation.portalmodule.dto.FavoriteIdsRequest;
import top.movie.recommendation.portalmodule.dto.UserProfile;
import top.movie.recommendation.portalmodule.dto.UserSettingsRequest;
import top.movie.recommendation.portalmodule.exception.PortalExceptions;
import top.movie.recommendation.portalmodule.mapper.ActorMapper;
import top.movie.recommendation.portalmodule.mapper.AnimeCharacterMapper;
import top.movie.recommendation.portalmodule.mapper.MovieMapper;
import top.movie.recommendation.portalmodule.mapper.UserFavoriteActorMapper;
import top.movie.recommendation.portalmodule.mapper.UserFavoriteAnimeCharacterMapper;
import top.movie.recommendation.portalmodule.mapper.UserFavoriteMovieMapper;
import top.movie.recommendation.portalmodule.mapper.UserMapper;
import top.movie.recommendation.portalmodule.model.User;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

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
    private final PasswordEncoder passwordEncoder;
    private final UserSessionService userSessionService;

    public UserProfile currentUser(String authorization) {
        return UserProfile.from(userSessionService.resolveActiveUser(authorization));
    }

    @Transactional
    public UserProfile updateSettings(String authorization, UserSettingsRequest request) {
        User user = userSessionService.resolveActiveUser(authorization);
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

    private void applySettings(User user, UserSettingsRequest request) {
        if (request.nickname() != null) {
            String nickname = request.nickname().trim();
            user.setNickname(nickname.isBlank() ? user.getUsername().trim() : nickname);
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
    }

    private List<Integer> normalizeIds(FavoriteIdsRequest request) {
        if (request == null || request.ids() == null) {
            return List.of();
        }
        Set<Integer> uniqueIds = new LinkedHashSet<>();
        request.ids().stream()
                .filter(Objects::nonNull)
                .forEach(uniqueIds::add);
        return List.copyOf(uniqueIds);
    }

    private void validateExisting(List<Integer> requested, List<Integer> existing, String message) {
        if (requested.isEmpty()) {
            return;
        }
        Set<Integer> existingSet = new LinkedHashSet<>(existing);
        if (existingSet.size() != requested.size()) {
            throw PortalExceptions.badRequest(message);
        }
    }
}
