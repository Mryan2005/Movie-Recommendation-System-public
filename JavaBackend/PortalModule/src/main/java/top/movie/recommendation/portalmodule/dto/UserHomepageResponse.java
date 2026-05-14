package top.movie.recommendation.portalmodule.dto;

public record UserHomepageResponse(
        PublicUserProfile profile,
        UserPreferenceResponse preferences
) {
}
