package top.movie.recommendation.portalmodule.dto;

import java.util.List;

public record UserHomepageResponse(
        PublicUserProfile profile,
        UserPreferenceResponse preferences,
        List<UserMovieListResponse> movieLists
) {
}
