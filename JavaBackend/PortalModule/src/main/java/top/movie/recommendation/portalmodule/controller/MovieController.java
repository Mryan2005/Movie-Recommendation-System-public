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

import java.util.List;

@RestController
@RequestMapping("/api/movies")
@RequiredArgsConstructor
public class MovieController {

    private final CatalogService catalogService;

    @GetMapping
    public ApiResponse<PageResponse<Movie>> listMovies(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String genre,
            @RequestParam(required = false) String genreExclude,
            @RequestParam(required = false) String language,
            @RequestParam(required = false) String mainType,
            @RequestParam(required = false) String releaseYear) {
        if ((keyword != null && !keyword.trim().isEmpty())
                || (genre != null && !genre.trim().isEmpty())
                || (genreExclude != null && !genreExclude.trim().isEmpty())
                || (language != null && !language.trim().isEmpty())
                || (mainType != null && !mainType.trim().isEmpty())
                || (releaseYear != null && !releaseYear.trim().isEmpty())) {
            return ApiResponse.ok(catalogService.searchMovies(keyword, genre, genreExclude, language, mainType, releaseYear, page, size));
        }
        return ApiResponse.ok(catalogService.listMovies(page, size));
    }

    @GetMapping("/latest")
    public ApiResponse<List<Movie>> latestMovies() {
        return ApiResponse.ok(catalogService.latestReleasedMovies(3));
    }

    @GetMapping("/{id}")
    public ApiResponse<Movie> movieDetail(@PathVariable Integer id) {
        return ApiResponse.ok(catalogService.movieDetail(id));
    }
}
