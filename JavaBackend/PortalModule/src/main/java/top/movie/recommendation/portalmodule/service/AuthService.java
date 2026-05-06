package top.movie.recommendation.portalmodule.service;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import top.movie.recommendation.portalmodule.dto.AuthResponse;
import top.movie.recommendation.portalmodule.dto.LoginRequest;
import top.movie.recommendation.portalmodule.dto.RegisterRequest;
import top.movie.recommendation.portalmodule.dto.UserProfile;
import top.movie.recommendation.portalmodule.exception.BusinessException;
import top.movie.recommendation.portalmodule.mapper.UserMapper;
import top.movie.recommendation.portalmodule.model.User;
import top.movie.recommendation.portalmodule.security.JwtTokenService;
import top.movie.recommendation.portalmodule.security.TokenClaims;

import java.util.Locale;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenService jwtTokenService;

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String username = request.username().trim();
        String email = normalizeEmail(request.email());
        String nickname = normalizeNickname(request.nickname(), username);

        if (!request.password().equals(request.confirmPassword())) {
            throw badRequest("两次输入的密码不一致");
        }
        if (userMapper.countActiveByUsername(username) > 0) {
            throw conflict("用户名已存在");
        }
        if (userMapper.countActiveByEmail(email) > 0) {
            throw conflict("邮箱已注册");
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

        userMapper.insert(user);
        return createAuthResponse(user, false);
    }

    public AuthResponse login(LoginRequest request) {
        String account = normalizeAccount(request.account());
        User user = userMapper.findActiveByAccount(account);
        if (user == null || !passwordEncoder.matches(request.password(), user.getPassword())) {
            throw unauthorized("账号或密码错误");
        }
        return createAuthResponse(user, request.remember());
    }

    public UserProfile currentUser(String authorization) {
        return UserProfile.from(resolveActiveUser(authorization));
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

    private User resolveActiveUser(String authorization) {
        String token = resolveBearerToken(authorization);
        TokenClaims claims = jwtTokenService.parse(token);
        User user = userMapper.findActiveById(claims.userId());
        if (user == null) {
            throw unauthorized("登录用户不存在或已被禁用");
        }
        return user;
    }

    private String resolveBearerToken(String authorization) {
        if (authorization == null || authorization.isBlank()) {
            throw unauthorized("请先登录");
        }
        String prefix = "Bearer ";
        if (!authorization.regionMatches(true, 0, prefix, 0, prefix.length())) {
            throw unauthorized("登录状态无效");
        }
        return authorization.substring(prefix.length()).trim();
    }

    private BusinessException badRequest(String message) {
        return new BusinessException(40000, HttpStatus.BAD_REQUEST, message);
    }

    private BusinessException unauthorized(String message) {
        return new BusinessException(40100, HttpStatus.UNAUTHORIZED, message);
    }

    private BusinessException conflict(String message) {
        return new BusinessException(40900, HttpStatus.CONFLICT, message);
    }
}
