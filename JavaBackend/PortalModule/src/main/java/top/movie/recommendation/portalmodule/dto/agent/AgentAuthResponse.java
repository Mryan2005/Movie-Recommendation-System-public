package top.movie.recommendation.portalmodule.dto.agent;

public record AgentAuthResponse(
        String token,
        String tokenType,
        long expiresIn,
        AgentProfile agent
) {
}
