package top.movie.recommendation.portalmodule.controller;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import top.movie.recommendation.portalmodule.dto.ApiResponse;
import top.movie.recommendation.portalmodule.dto.AuthLoginRequest;
import top.movie.recommendation.portalmodule.dto.AuthRegisterRequest;
import top.movie.recommendation.portalmodule.dto.AuthUserResponse;
import top.movie.recommendation.portalmodule.service.InMemoryAuthService;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final InMemoryAuthService authService;

    public AuthController(InMemoryAuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/register")
    public ApiResponse<AuthUserResponse> register(@RequestBody AuthRegisterRequest request) {
        return authService.register(request);
    }

    @PostMapping("/login")
    public ApiResponse<AuthUserResponse> login(@RequestBody AuthLoginRequest request) {
        return authService.login(request);
    }
}
