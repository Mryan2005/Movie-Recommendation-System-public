package top.movie.recommendation.portalmodule.service;

import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import top.movie.recommendation.portalmodule.dto.AuthResponse;
import top.movie.recommendation.portalmodule.dto.LoginRequest;
import top.movie.recommendation.portalmodule.dto.RegisterRequest;
import top.movie.recommendation.portalmodule.dto.UserProfile;
import top.movie.recommendation.portalmodule.exception.PortalExceptions;
import top.movie.recommendation.portalmodule.mapper.UserFavoriteActorMapper;
import top.movie.recommendation.portalmodule.mapper.UserFavoriteAnimeCharacterMapper;
import top.movie.recommendation.portalmodule.mapper.UserMapper;
import top.movie.recommendation.portalmodule.model.User;
import top.movie.recommendation.portalmodule.security.JwtTokenService;

import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserMapper userMapper;
    private final UserFavoriteActorMapper userFavoriteActorMapper;
    private final UserFavoriteAnimeCharacterMapper userFavoriteAnimeCharacterMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenService jwtTokenService;
    private final UserSessionService userSessionService;

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String username = request.username().trim();
        String email = normalizeEmail(request.email());
        String nickname = normalizeNickname(request.nickname(), username);

        if (!request.password().equals(request.confirmPassword())) {
            throw PortalExceptions.badRequest("两次输入的密码不一致");
        }
        if (userMapper.countActiveByUsername(username) > 0) {
            throw PortalExceptions.conflict("用户名已存在");
        }
        if (userMapper.countActiveByEmail(email) > 0) {
            throw PortalExceptions.conflict("邮箱已注册");
        }

        User user = new User();
        user.setUsername(username);
        user.setNickname(nickname);
        user.setEmail(email);
        user.setPassword(passwordEncoder.encode(request.password()));
        user.setSex(0);
        user.setAge(0);
        user.setAvatar("");
        user.setCity("");
        user.setPersonalSignature("");
        user.setSelfIntroduction("");

        // 保存喜欢的电影题材
        if (request.favoriteGenres() != null && !request.favoriteGenres().isBlank()) {
            user.setFavoriteGenres(request.favoriteGenres().trim());
        }

        // 保存不喜欢的电影题材
        if (request.dislikedGenres() != null && !request.dislikedGenres().isBlank()) {
            user.setDislikedGenres(request.dislikedGenres().trim());
        }

        userMapper.insert(user);

        // 保存喜欢的演员
        List<Integer> actorIds = request.favoriteActorIds();
        if (actorIds != null && !actorIds.isEmpty()) {
            userFavoriteActorMapper.insertBatch(user.getId(), actorIds);
        }

        // 保存关注的角色
        List<Integer> roleIds = request.favoriteRoleIds();
        if (roleIds != null && !roleIds.isEmpty()) {
            userFavoriteAnimeCharacterMapper.insertBatch(user.getId(), roleIds);
        }

        return createAuthResponse(user, false);
    }

    public AuthResponse login(LoginRequest request) {
        String account = normalizeAccount(request.account());
        User user = userMapper.findActiveByAccount(account);
        if (user == null || !passwordEncoder.matches(request.password(), user.getPassword())) {
            throw PortalExceptions.unauthorized("账号或密码错误");
        }
        return createAuthResponse(user, request.remember());
    }

    public UserProfile currentUser(String authorization) {
        return UserProfile.from(userSessionService.resolveActiveUser(authorization));
    }

    private AuthResponse createAuthResponse(User user, boolean remember) {
        JwtTokenService.TokenIssue tokenIssue = jwtTokenService.issue(user, remember);
        return new AuthResponse(tokenIssue.token(), "Bearer", tokenIssue.expiresIn(), UserProfile.from(user));
    }

    private String normalizeAccount(String account) {
        String trimmed = account.trim();
        return trimmed.contains("@") ? normalizeEmail(trimmed) : trimmed;
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private String normalizeNickname(String nickname, String username) {
        if (nickname == null || nickname.isBlank()) {
            return username;
        }
        return nickname.trim();
    }

}
