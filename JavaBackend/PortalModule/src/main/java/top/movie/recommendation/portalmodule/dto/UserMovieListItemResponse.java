package top.movie.recommendation.portalmodule.dto;

import top.movie.recommendation.portalmodule.model.Movie;

public record UserMovieListItemResponse(Integer id, Integer listId, Movie movie, String note) {
}
