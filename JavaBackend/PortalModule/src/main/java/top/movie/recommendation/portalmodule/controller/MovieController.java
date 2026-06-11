package top.movie.recommendation.portalmodule.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import top.movie.recommendation.portalmodule.dto.ApiResponse;
import top.movie.recommendation.portalmodule.dto.MovieCommentRequest;
import top.movie.recommendation.portalmodule.dto.PageResponse;
import top.movie.recommendation.portalmodule.model.AnimeCharacter;
import top.movie.recommendation.portalmodule.model.Movie;
import top.movie.recommendation.portalmodule.model.MovieComment;
import top.movie.recommendation.portalmodule.model.User;
import com.fasterxml.jackson.databind.JsonNode;
import top.movie.recommendation.portalmodule.service.CatalogService;
import top.movie.recommendation.portalmodule.service.RecommendationClient;
import top.movie.recommendation.portalmodule.service.UserSessionService;

import java.util.List;

@RestController
@RequestMapping("/api/movies")
@RequiredArgsConstructor
public class MovieController {

    private final CatalogService catalogService;
    private final UserSessionService userSessionService;
    private final RecommendationClient recommendationClient;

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

    @PostMapping("/{id}/comments")
    public ApiResponse<Void> createComment(
            @PathVariable Integer id,
            @Valid @RequestBody MovieCommentRequest request,
            @RequestHeader(HttpHeaders.AUTHORIZATION) String authorization) {
        User user = userSessionService.resolveActiveUser(authorization);
        catalogService.createComment(user.getId(), id, request.rating(), request.content());
        return ApiResponse.ok("评论已发布", null);
    }

    @GetMapping("/{id}/comments")
    public ApiResponse<List<MovieComment>> listComments(
            @PathVariable Integer id,
            @RequestParam(defaultValue = "newest") String sort,
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization) {
        Integer currentUserId = null;
        if (authorization != null && !authorization.isEmpty()) {
            try {
                User user = userSessionService.resolveActiveUser(authorization);
                currentUserId = user.getId();
            } catch (Exception ignored) {
            }
        }
        return ApiResponse.ok(catalogService.listComments(id, sort, currentUserId));
    }

    @PostMapping("/comments/{commentId}/like")
    public ApiResponse<Boolean> toggleLike(
            @PathVariable Integer commentId,
            @RequestHeader(HttpHeaders.AUTHORIZATION) String authorization) {
        User user = userSessionService.resolveActiveUser(authorization);
        boolean liked = catalogService.toggleCommentLike(user.getId(), commentId);
        return ApiResponse.ok(liked ? "已点赞" : "已取消点赞", liked);
    }

    @DeleteMapping("/comments/{commentId}")
    public ApiResponse<Void> deleteComment(
            @PathVariable Integer commentId,
            @RequestHeader(HttpHeaders.AUTHORIZATION) String authorization) {
        User user = userSessionService.resolveActiveUser(authorization);
        catalogService.deleteOwnComment(user.getId(), commentId);
        return ApiResponse.ok("评论已删除", null);
    }

    @GetMapping("/{id}/characters")
    public ApiResponse<List<AnimeCharacter>> movieCharacters(@PathVariable Integer id) {
        return ApiResponse.ok(catalogService.getCharactersByMovie(id));
    }

    @GetMapping("/comments/my")
    public ApiResponse<List<MovieComment>> myComments(
            @RequestHeader(HttpHeaders.AUTHORIZATION) String authorization) {
        User user = userSessionService.resolveActiveUser(authorization);
        return ApiResponse.ok(catalogService.listMyComments(user.getId()));
    }

    @GetMapping("/recommendations")
    public ApiResponse<JsonNode> getRecommendations(
            @RequestHeader(HttpHeaders.AUTHORIZATION) String authorization,
            @RequestParam(defaultValue = "20") int topK) {
        User user = userSessionService.resolveActiveUser(authorization);
        JsonNode result = recommendationClient.getRecommendations(user.getId(), topK);
        if (result == null) {
            return ApiResponse.error(503, "Recommendation service unavailable");
        }
        return ApiResponse.ok(result);
    }
}
