package top.movie.recommendation.portalmodule.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import top.movie.recommendation.portalmodule.dto.ApiResponse;
import top.movie.recommendation.portalmodule.dto.PageResponse;
import top.movie.recommendation.portalmodule.model.AnimeCharacter;
import top.movie.recommendation.portalmodule.model.Movie;
import top.movie.recommendation.portalmodule.service.CatalogService;

import java.util.List;

@RestController
@RequestMapping("/api/anime-characters")
@RequiredArgsConstructor
public class AnimeCharacterController {

    private final CatalogService catalogService;

    @GetMapping
    public ApiResponse<PageResponse<AnimeCharacter>> listCharacters(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String keyword) {
        if (keyword != null && !keyword.trim().isEmpty()) {
            return ApiResponse.ok(catalogService.searchAnimeCharacters(keyword, page, size));
        }
        return ApiResponse.ok(catalogService.listAnimeCharacters(page, size));
    }

    @GetMapping("/{id}")
    public ApiResponse<AnimeCharacter> characterDetail(@PathVariable Integer id) {
        return ApiResponse.ok(catalogService.animeCharacterDetail(id));
    }

    @GetMapping("/{id}/movies")
    public ApiResponse<List<Movie>> linkedMovies(@PathVariable Integer id) {
        return ApiResponse.ok(catalogService.getLinkedMovies(id));
    }
}
