package top.movie.recommendation.portalmodule.security;

import java.time.Instant;

public record AgentTokenClaims(
        Integer agentId,
        String username,
        Instant expiresAt
) {
}
