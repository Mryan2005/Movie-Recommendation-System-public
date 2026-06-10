package top.movie.recommendation.portalmodule.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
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
import top.movie.recommendation.portalmodule.model.CharacterComment;
import top.movie.recommendation.portalmodule.model.Movie;
import top.movie.recommendation.portalmodule.model.User;
import top.movie.recommendation.portalmodule.service.CatalogService;
import top.movie.recommendation.portalmodule.service.UserSessionService;

import java.util.List;

@RestController
@RequestMapping("/api/anime-characters")
@RequiredArgsConstructor
public class AnimeCharacterController {

    private final CatalogService catalogService;
    private final UserSessionService userSessionService;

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

    @PostMapping("/{id}/comments")
    public ApiResponse<Void> createComment(@PathVariable Integer id, @Valid @RequestBody MovieCommentRequest request, @RequestHeader(HttpHeaders.AUTHORIZATION) String authorization) {
        User user = userSessionService.resolveActiveUser(authorization);
        catalogService.createCharacterComment(user.getId(), id, request.rating(), request.content());
        return ApiResponse.ok("评论已发布", null);
    }

    @GetMapping("/{id}/comments")
    public ApiResponse<List<CharacterComment>> listComments(@PathVariable Integer id, @RequestParam(defaultValue = "newest") String sort, @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization) {
        Integer currentUserId = null;
        if (authorization != null && !authorization.isEmpty()) {
            try { currentUserId = userSessionService.resolveActiveUser(authorization).getId(); } catch (Exception ignored) {}
        }
        return ApiResponse.ok(catalogService.listCharacterComments(id, sort, currentUserId));
    }

    @PostMapping("/comments/{commentId}/like")
    public ApiResponse<Boolean> toggleLike(@PathVariable Integer commentId, @RequestHeader(HttpHeaders.AUTHORIZATION) String authorization) {
        User user = userSessionService.resolveActiveUser(authorization);
        boolean liked = catalogService.toggleCharacterCommentLike(user.getId(), commentId);
        return ApiResponse.ok(liked ? "已点赞" : "已取消点赞", liked);
    }

    @DeleteMapping("/comments/{commentId}")
    public ApiResponse<Void> deleteComment(
            @PathVariable Integer commentId,
            @RequestHeader(HttpHeaders.AUTHORIZATION) String authorization) {
        User user = userSessionService.resolveActiveUser(authorization);
        catalogService.deleteOwnCharacterComment(user.getId(), commentId);
        return ApiResponse.ok("评论已删除", null);
    }
}
