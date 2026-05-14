package top.movie.recommendation.portalmodule.dto;

import java.util.List;

public record UserPreferenceRequest(
        List<Integer> favoriteActorIds,
        List<Integer> favoriteRoleIds,
        List<Integer> favoriteMovieIds,
        List<LanguageItem> favoriteLanguages,
        List<CosplayRoleItem> cosplayRoles,
        List<CustomRoleItem> customRoles,
        List<CustomMovieItem> customMovies
) {

    public record LanguageItem(String name, String imageUrl) {
    }

    public record CosplayRoleItem(String name, String source, String imageUrl) {
    }

    public record CustomRoleItem(String name, String source, String summary, List<String> traits, String imageUrl) {
    }

    public record CustomMovieItem(
            String title,
            String genre,
            String language,
            String type,
            String director,
            String summary,
            String year,
            String imageUrl
    ) {
    }
}
