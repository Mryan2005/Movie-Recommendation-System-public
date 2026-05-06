package top.movie.recommendation.portalmodule.security;

import java.time.Instant;

public record TokenClaims(
        Integer userId,
        String username,
        String email,
        Instant expiresAt
) {
}
