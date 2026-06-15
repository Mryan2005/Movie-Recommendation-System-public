package top.movie.recommendation.portalmodule.service;

import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import top.movie.recommendation.portalmodule.dto.agent.AgentAuthResponse;
import top.movie.recommendation.portalmodule.dto.agent.AgentLoginRequest;
import top.movie.recommendation.portalmodule.dto.agent.AgentProfile;
import top.movie.recommendation.portalmodule.dto.agent.AgentRegisterRequest;
import top.movie.recommendation.portalmodule.exception.PortalExceptions;
import top.movie.recommendation.portalmodule.mapper.AgentMapper;
import top.movie.recommendation.portalmodule.model.Agent;
import top.movie.recommendation.portalmodule.security.AgentJwtTokenService;

@Service
@RequiredArgsConstructor
public class AgentAuthService {

    private final AgentMapper agentMapper;
    private final PasswordEncoder passwordEncoder;
    private final AgentJwtTokenService agentJwtTokenService;
    private final AgentSessionService agentSessionService;

    @Transactional
    public AgentAuthResponse register(AgentRegisterRequest request) {
        String username = request.username().trim();
        String nickname = normalizeNickname(request.nickname(), username);

        if (!request.password().equals(request.confirmPassword())) {
            throw PortalExceptions.badRequest("两次输入的密码不一致");
        }
        if (agentMapper.countByUsername(username) > 0) {
            throw PortalExceptions.conflict("用户名已存在");
        }

        Agent agent = new Agent();
        agent.setUsername(username);
        agent.setNickname(nickname);
        agent.setPasswordHash(passwordEncoder.encode(request.password()));
        agent.setAge(0);
        agent.setGender(0);
        agent.setOccupation("");
        agent.setInterestsJson("");

        agentMapper.insert(agent);
        return createAuthResponse(agent, false);
    }

    public AgentAuthResponse login(AgentLoginRequest request) {
        String username = request.username().trim();
        Agent agent = agentMapper.findByUsername(username);
        if (agent == null || !passwordEncoder.matches(request.password(), agent.getPasswordHash())) {
            throw PortalExceptions.unauthorized("账号或密码错误");
        }
        return createAuthResponse(agent, request.remember());
    }

    public AgentProfile currentAgent(String authorization) {
        return AgentProfile.from(agentSessionService.resolveActiveAgent(authorization));
    }

    @Transactional
    public AgentProfile updateProfile(String authorization,
                                      String nickname, Integer age, Integer gender,
                                      String occupation, String interestsJson,
                                      String favoriteGenres, String dislikedGenres,
                                      String email) {
        Agent agent = agentSessionService.resolveActiveAgent(authorization);

        String normalizedNickname = null;
        if (nickname != null && !nickname.isBlank()) {
            normalizedNickname = nickname.trim();
        }

        agentMapper.updateProfile(
                agent.getId(),
                normalizedNickname,
                age,
                gender,
                occupation != null && !occupation.isBlank() ? occupation.trim() : null,
                interestsJson != null && !interestsJson.isBlank() ? interestsJson.trim() : null,
                favoriteGenres != null && !favoriteGenres.isBlank() ? favoriteGenres.trim() : null,
                dislikedGenres != null && !dislikedGenres.isBlank() ? dislikedGenres.trim() : null,
                email != null && !email.isBlank() ? email.trim() : null
        );

        // Reload to get updated fields
        Agent updated = agentMapper.findById(agent.getId());
        if (updated == null) {
            throw PortalExceptions.notFound("代理不存在");
        }
        return AgentProfile.from(updated);
    }

    private AgentAuthResponse createAuthResponse(Agent agent, boolean remember) {
        AgentJwtTokenService.TokenIssue tokenIssue = agentJwtTokenService.issue(agent, remember);
        return new AgentAuthResponse(tokenIssue.token(), "Bearer", tokenIssue.expiresIn(), AgentProfile.from(agent));
    }

    private String normalizeNickname(String nickname, String username) {
        if (nickname == null || nickname.isBlank()) {
            return username;
        }
        return nickname.trim();
    }
}
