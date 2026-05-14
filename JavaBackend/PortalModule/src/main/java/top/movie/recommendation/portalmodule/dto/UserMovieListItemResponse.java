package top.movie.recommendation.portalmodule.dto;

import top.movie.recommendation.portalmodule.model.Movie;

public record UserMovieListItemResponse(Integer id, Movie movie, String note) {
}
