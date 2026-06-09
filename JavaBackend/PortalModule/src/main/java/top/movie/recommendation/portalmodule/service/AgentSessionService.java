package top.movie.recommendation.portalmodule.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import top.movie.recommendation.portalmodule.exception.PortalExceptions;
import top.movie.recommendation.portalmodule.mapper.AgentMapper;
import top.movie.recommendation.portalmodule.model.Agent;
import top.movie.recommendation.portalmodule.security.AgentJwtTokenService;
import top.movie.recommendation.portalmodule.security.AgentTokenClaims;

@Service
@RequiredArgsConstructor
public class AgentSessionService {

    private final AgentMapper agentMapper;
    private final AgentJwtTokenService agentJwtTokenService;

    public Agent resolveActiveAgent(String authorization) {
        String token = resolveBearerToken(authorization);
        AgentTokenClaims claims = agentJwtTokenService.parse(token);
        Agent agent = agentMapper.findById(claims.agentId());
        if (agent == null) {
            throw PortalExceptions.unauthorized("Agent 不存在或已被禁用");
        }
        return agent;
    }

    private String resolveBearerToken(String authorization) {
        if (authorization == null || authorization.isBlank()) {
            throw PortalExceptions.unauthorized("请先登录");
        }
        String prefix = "Bearer ";
        if (!authorization.startsWith(prefix)) {
            throw PortalExceptions.unauthorized("登录状态无效");
        }
        return authorization.substring(prefix.length()).trim();
    }
}
