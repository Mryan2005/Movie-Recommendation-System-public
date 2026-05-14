package top.movie.recommendation.portalmodule.dto;

import top.movie.recommendation.portalmodule.model.Actor;
import top.movie.recommendation.portalmodule.model.AnimeCharacter;
import top.movie.recommendation.portalmodule.model.Movie;

import java.util.List;

public record UserPreferenceResponse(
        List<Actor> favoriteActors,
        List<AnimeCharacter> favoriteRoles,
        List<Movie> favoriteMovies,
        List<LanguageItem> favoriteLanguages,
        List<CosplayRoleItem> cosplayRoles,
        List<CustomRoleItem> customRoles,
        List<CustomMovieItem> customMovies
) {

    public record LanguageItem(Integer id, String name, String imageUrl) {
    }

    public record CosplayRoleItem(Integer id, String name, String source, String imageUrl) {
    }

    public record CustomRoleItem(Integer id, String name, String source, String summary, List<String> traits, String imageUrl) {
    }

    public record CustomMovieItem(
            Integer id,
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
