package top.movie.recommendation.portalmodule.service;

import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import top.movie.recommendation.portalmodule.dto.ChangePasswordRequest;
import top.movie.recommendation.portalmodule.dto.FavoriteIdsRequest;
import top.movie.recommendation.portalmodule.dto.PublicUserProfile;
import top.movie.recommendation.portalmodule.dto.UserHomepageResponse;
import top.movie.recommendation.portalmodule.dto.UserMovieListItemRequest;
import top.movie.recommendation.portalmodule.dto.UserMovieListItemResponse;
import top.movie.recommendation.portalmodule.dto.UserMovieListItemUpdateRequest;
import top.movie.recommendation.portalmodule.dto.UserMovieListRequest;
import top.movie.recommendation.portalmodule.dto.UserMovieListResponse;
import top.movie.recommendation.portalmodule.dto.UserPreferenceRequest;
import top.movie.recommendation.portalmodule.dto.UserPreferenceResponse;
import top.movie.recommendation.portalmodule.dto.UserProfile;
import top.movie.recommendation.portalmodule.dto.UserSettingsRequest;
import top.movie.recommendation.portalmodule.exception.PortalExceptions;
import top.movie.recommendation.portalmodule.mapper.UserMapper;
import top.movie.recommendation.portalmodule.model.User;

import java.util.List;
import java.util.function.Consumer;

/** 用户操作的入口。在访问偏好或片单前校验会话，由此处统一控制写入事务。 */
@Service
@RequiredArgsConstructor
public class UserService {

    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;
    private final UserSessionService userSessionService;
    private final UserPreferenceService preferences;
    private final UserMovieListService movieLists;

    public UserProfile currentUser(String authorization) {
        return UserProfile.from(userSessionService.resolveActiveUser(authorization));
    }

    @Transactional
    public UserProfile updateSettings(String authorization, UserSettingsRequest request) {
        User user = userSessionService.resolveActiveUser(authorization);

        if (request.username() != null && !request.username().trim().equals(user.getUsername())
                && userMapper.countActiveByUsername(request.username().trim()) > 0) {
            throw PortalExceptions.conflict("用户名已被占用");
        }
        if (request.email() != null && !request.email().trim().equals(user.getEmail())
                && userMapper.countActiveByEmail(request.email().trim()) > 0) {
            throw PortalExceptions.conflict("邮箱已被占用");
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
        preferences.updateFavoriteMovies(activeUserId(authorization), request);
    }

    @Transactional
    public void updateFavoriteAnimeCharacters(String authorization, FavoriteIdsRequest request) {
        preferences.updateFavoriteAnimeCharacters(activeUserId(authorization), request);
    }

    @Transactional
    public void updateFavoriteActors(String authorization, FavoriteIdsRequest request) {
        preferences.updateFavoriteActors(activeUserId(authorization), request);
    }

    public UserPreferenceResponse preferences(String authorization) {
        return preferences.findByUserId(activeUserId(authorization));
    }

    @Transactional
    public void updatePreferences(String authorization, UserPreferenceRequest request) {
        preferences.updatePreferences(activeUserId(authorization), request);
    }

    public UserHomepageResponse publicProfile(Integer userId) {
        User user = userMapper.findActiveById(userId);
        if (user == null) {
            throw PortalExceptions.badRequest("用户不存在");
        }
        return new UserHomepageResponse(
                PublicUserProfile.from(user),
                preferences.findByUserId(user.getId()),
                movieLists.findByUserId(user.getId())
        );
    }

    public List<UserMovieListResponse> listMovieList(String authorization) {
        return movieLists.findByUserId(activeUserId(authorization));
    }

    @Transactional
    public UserMovieListResponse createMovieList(String authorization, UserMovieListRequest request) {
        return movieLists.create(activeUserId(authorization), request);
    }

    @Transactional
    public void deleteMovieList(String authorization, Integer listId) {
        movieLists.delete(activeUserId(authorization), listId);
    }

    @Transactional
    public UserMovieListItemResponse addMovieListItem(String authorization, UserMovieListItemRequest request) {
        return movieLists.addItem(activeUserId(authorization), request);
    }

    @Transactional
    public void updateMovieListItem(String authorization, Integer itemId, UserMovieListItemUpdateRequest request) {
        movieLists.updateItem(activeUserId(authorization), itemId, request);
    }

    @Transactional
    public void deleteMovieListItem(String authorization, Integer itemId) {
        movieLists.deleteItem(activeUserId(authorization), itemId);
    }

    /** 在同一事务中清理偏好和片单后，软删除用户。 */
    @Transactional
    public void deactivateUser(String authorization) {
        User user = userSessionService.resolveActiveUser(authorization);
        preferences.deleteByUserId(user.getId());
        movieLists.deleteByUserId(user.getId());
        user.setIsDeleted(true);
        userMapper.updateProfile(user);
    }

    private Integer activeUserId(String authorization) {
        return userSessionService.resolveActiveUser(authorization).getId();
    }

    private void applySettings(User user, UserSettingsRequest request) {
        setTextIfPresent(request.username(), user::setUsername);
        if (request.nickname() != null) {
            String nickname = request.nickname().trim();
            user.setNickname(nickname.isBlank() ? user.getUsername().trim() : nickname);
        }
        setTextIfPresent(request.email(), user::setEmail);
        if (request.sex() != null) {
            user.setSex(request.sex());
        }
        if (request.age() != null) {
            user.setAge(request.age());
        }
        setTextIfPresent(request.avatar(), user::setAvatar);
        setTextIfPresent(request.city(), user::setCity);
        setTextIfPresent(request.personalSignature(), user::setPersonalSignature);
        setTextIfPresent(request.selfIntroduction(), user::setSelfIntroduction);
        setTextIfPresent(request.favoriteGenres(), user::setFavoriteGenres);
        setTextIfPresent(request.dislikedGenres(), user::setDislikedGenres);
        if (request.isPublic() != null) {
            user.setIsPublic(request.isPublic());
        }
        if (request.useForRecommendation() != null) {
            user.setUseForRecommendation(request.useForRecommendation());
        }
    }

    /** PATCH 中缺失的字段应保持原值，显式传入空字符串则清空。 */
    private void setTextIfPresent(String value, Consumer<String> setter) {
        if (value != null) {
            setter.accept(value.trim());
        }
    }
}
