package top.movie.recommendation.portalmodule.dto.agent;

import top.movie.recommendation.portalmodule.model.Agent;
import top.movie.recommendation.portalmodule.security.AgentJwtTokenService;

public record AgentAuthResponse(
        String token,
        String tokenType,
        long expiresIn,
        AgentProfile agent
) {

    public static AgentAuthResponse from(AgentJwtTokenService.TokenIssue tokenIssue, Agent agent) {
        return new AgentAuthResponse(
                tokenIssue.token(),
                "Bearer",
                tokenIssue.expiresIn(),
                AgentProfile.from(agent)
        );
    }
}
