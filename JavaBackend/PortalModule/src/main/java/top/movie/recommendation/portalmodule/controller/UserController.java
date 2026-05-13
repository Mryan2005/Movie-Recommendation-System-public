package top.movie.recommendation.portalmodule.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import top.movie.recommendation.portalmodule.dto.ApiResponse;
import top.movie.recommendation.portalmodule.dto.ChangePasswordRequest;
import top.movie.recommendation.portalmodule.dto.FavoriteIdsRequest;
import top.movie.recommendation.portalmodule.dto.UserProfile;
import top.movie.recommendation.portalmodule.dto.UserSettingsRequest;
import top.movie.recommendation.portalmodule.service.UserService;

@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    @GetMapping("/me")
    public ApiResponse<UserProfile> currentUser(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization) {
        return ApiResponse.ok(userService.currentUser(authorization));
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
}
