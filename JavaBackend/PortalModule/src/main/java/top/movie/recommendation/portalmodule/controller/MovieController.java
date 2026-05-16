package top.movie.recommendation.portalmodule.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import top.movie.recommendation.portalmodule.dto.ApiResponse;
import top.movie.recommendation.portalmodule.dto.PageResponse;
import top.movie.recommendation.portalmodule.model.Movie;
import top.movie.recommendation.portalmodule.service.CatalogService;

@RestController
@RequestMapping("/api/movies")
@RequiredArgsConstructor
public class MovieController {

    private final CatalogService catalogService;

    @GetMapping
    public ApiResponse<PageResponse<Movie>> listMovies(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String keyword) {
        if (keyword != null && !keyword.trim().isEmpty()) {
            return ApiResponse.ok(catalogService.searchMovies(keyword.trim(), page, size));
        }
        return ApiResponse.ok(catalogService.listMovies(page, size));
    }

    @GetMapping("/{id}")
    public ApiResponse<Movie> movieDetail(@PathVariable Integer id) {
        return ApiResponse.ok(catalogService.movieDetail(id));
    }
}
