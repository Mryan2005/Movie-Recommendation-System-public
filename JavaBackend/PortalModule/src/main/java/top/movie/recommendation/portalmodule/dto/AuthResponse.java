package top.movie.recommendation.portalmodule.dto;

public record AuthResponse(
        String token,
        String tokenType,
        long expiresIn,
        AuthUser user
) {
}
