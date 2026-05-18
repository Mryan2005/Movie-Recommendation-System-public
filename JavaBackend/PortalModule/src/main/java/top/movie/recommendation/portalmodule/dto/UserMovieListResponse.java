package top.movie.recommendation.portalmodule.dto;

import java.util.List;

public record UserMovieListResponse(
        Integer id,
        String name,
        List<UserMovieListItemResponse> items
) {
}
