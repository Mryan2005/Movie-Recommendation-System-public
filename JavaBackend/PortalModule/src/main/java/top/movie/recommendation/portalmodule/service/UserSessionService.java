package top.movie.recommendation.portalmodule.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import top.movie.recommendation.portalmodule.exception.PortalExceptions;
import top.movie.recommendation.portalmodule.mapper.UserMapper;
import top.movie.recommendation.portalmodule.model.User;
import top.movie.recommendation.portalmodule.security.JwtTokenService;
import top.movie.recommendation.portalmodule.security.TokenClaims;

@Service
@RequiredArgsConstructor
public class UserSessionService {

    private final UserMapper userMapper;
    private final JwtTokenService jwtTokenService;

    public User resolveActiveUser(String authorization) {
        String token = resolveBearerToken(authorization);
        TokenClaims claims = jwtTokenService.parse(token);
        User user = userMapper.findActiveById(claims.userId());
        if (user == null) {
            throw PortalExceptions.unauthorized("登录用户不存在或已被禁用");
        }
        return user;
    }

    private String resolveBearerToken(String authorization) {
        if (authorization == null || authorization.isBlank()) {
            throw PortalExceptions.unauthorized("请先登录");
        }
        String prefix = "Bearer ";
        if (!authorization.regionMatches(true, 0, prefix, 0, prefix.length())) {
            throw PortalExceptions.unauthorized("登录状态无效");
        }
        return authorization.substring(prefix.length()).trim();
    }
}
