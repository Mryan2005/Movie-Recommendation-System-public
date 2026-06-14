package top.movie.recommendation.portalmodule.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import top.movie.recommendation.portalmodule.dto.ApiResponse;
import top.movie.recommendation.portalmodule.dto.ChangePasswordRequest;
import top.movie.recommendation.portalmodule.dto.FavoriteIdsRequest;
import top.movie.recommendation.portalmodule.dto.PageResponse;
import top.movie.recommendation.portalmodule.dto.PublicUserProfile;
import top.movie.recommendation.portalmodule.dto.UserHomepageResponse;
import top.movie.recommendation.portalmodule.dto.UserMovieListRequest;
import top.movie.recommendation.portalmodule.dto.UserMovieListItemRequest;
import top.movie.recommendation.portalmodule.dto.UserMovieListItemResponse;
import top.movie.recommendation.portalmodule.dto.UserMovieListResponse;
import top.movie.recommendation.portalmodule.dto.UserMovieListItemUpdateRequest;
import top.movie.recommendation.portalmodule.dto.UserPreferenceRequest;
import top.movie.recommendation.portalmodule.dto.UserPreferenceResponse;
import top.movie.recommendation.portalmodule.dto.UserProfile;
import top.movie.recommendation.portalmodule.dto.UserSettingsRequest;
import top.movie.recommendation.portalmodule.service.CatalogService;
import top.movie.recommendation.portalmodule.service.UserService;

import java.util.List;

@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;
    private final CatalogService catalogService;

    @GetMapping("/me")
    public ApiResponse<UserProfile> currentUser(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization) {
        return ApiResponse.ok(userService.currentUser(authorization));
    }

    @GetMapping("/search")
    public ApiResponse<PageResponse<PublicUserProfile>> searchUsers(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String city) {
        return ApiResponse.ok(catalogService.searchUsers(keyword, city, page, size));
    }

    @PatchMapping("/me/settings")
    public ApiResponse<UserProfile> updateSettings(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @Valid @RequestBody UserSettingsRequest request) {
        return ApiResponse.ok("更新成功", userService.updateSettings(authorization, request));
    }

    @PatchMapping("/me/password")
    public ApiResponse<Void> changePassword(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @Valid @RequestBody ChangePasswordRequest request) {
        userService.changePassword(authorization, request);
        return ApiResponse.ok("密码已更新", null);
    }

    @GetMapping("/me/preferences")
    public ApiResponse<UserPreferenceResponse> preferences(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization) {
        return ApiResponse.ok(userService.preferences(authorization));
    }

    @PutMapping("/me/preferences")
    public ApiResponse<Void> updatePreferences(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @RequestBody UserPreferenceRequest request) {
        userService.updatePreferences(authorization, request);
        return ApiResponse.ok("已更新偏好摘要", null);
    }

    @GetMapping("/{userId}/profile")
    public ApiResponse<UserHomepageResponse> publicProfile(@PathVariable Integer userId) {
        return ApiResponse.ok(userService.publicProfile(userId));
    }

    @GetMapping("/me/movie-list")
    public ApiResponse<List<UserMovieListResponse>> listMovieList(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization) {
        return ApiResponse.ok(userService.listMovieList(authorization));
    }

    @PostMapping("/me/movie-lists")
    public ApiResponse<UserMovieListResponse> createMovieList(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @RequestBody UserMovieListRequest request) {
        return ApiResponse.ok("片单已创建", userService.createMovieList(authorization, request));
    }

    @DeleteMapping("/me/movie-lists/{listId}")
    public ApiResponse<Void> deleteMovieList(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable Integer listId) {
        userService.deleteMovieList(authorization, listId);
        return ApiResponse.ok("片单已删除", null);
    }

    @PostMapping("/me/movie-list")
    public ApiResponse<UserMovieListItemResponse> addMovieListItem(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @RequestBody UserMovieListItemRequest request) {
        return ApiResponse.ok("已加入片单", userService.addMovieListItem(authorization, request));
    }

    @PatchMapping("/me/movie-list/{itemId}")
    public ApiResponse<Void> updateMovieListItem(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable Integer itemId,
            @RequestBody UserMovieListItemUpdateRequest request) {
        userService.updateMovieListItem(authorization, itemId, request);
        return ApiResponse.ok("片单已更新", null);
    }

    @DeleteMapping("/me/movie-list/{itemId}")
    public ApiResponse<Void> deleteMovieListItem(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable Integer itemId) {
        userService.deleteMovieListItem(authorization, itemId);
        return ApiResponse.ok("已移除片单", null);
    }

    @PutMapping("/me/favorites/movies")
    public ApiResponse<Void> updateFavoriteMovies(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @RequestBody FavoriteIdsRequest request) {
        userService.updateFavoriteMovies(authorization, request);
        return ApiResponse.ok("已更新收藏电影", null);
    }

    @PutMapping("/me/favorites/anime-characters")
    public ApiResponse<Void> updateFavoriteCharacters(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @RequestBody FavoriteIdsRequest request) {
        userService.updateFavoriteAnimeCharacters(authorization, request);
        return ApiResponse.ok("已更新收藏角色", null);
    }

    @PutMapping("/me/favorites/actors")
    public ApiResponse<Void> updateFavoriteActors(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @RequestBody FavoriteIdsRequest request) {
        userService.updateFavoriteActors(authorization, request);
        return ApiResponse.ok("已更新收藏演员", null);
    }

    @DeleteMapping("/me")
    public ApiResponse<Void> deleteAccount(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization) {
        userService.deactivateUser(authorization);
        return ApiResponse.ok("账号已注销，所有关联数据已清除", null);
    }
}
