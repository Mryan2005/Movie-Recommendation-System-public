package top.movie.recommendation.portalmodule.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import top.movie.recommendation.portalmodule.dto.ApiResponse;
import top.movie.recommendation.portalmodule.dto.agent.AgentAuthResponse;
import top.movie.recommendation.portalmodule.dto.agent.AgentLoginRequest;
import top.movie.recommendation.portalmodule.dto.agent.AgentProfile;
import top.movie.recommendation.portalmodule.dto.agent.AgentProfileUpdateRequest;
import top.movie.recommendation.portalmodule.dto.agent.AgentRegisterRequest;
import top.movie.recommendation.portalmodule.service.AgentAuthService;

@RestController
@RequestMapping("/api/agent")
@RequiredArgsConstructor
public class AgentAuthController {

    private final AgentAuthService agentAuthService;

    @PostMapping("/register")
    public ApiResponse<AgentAuthResponse> register(@Valid @RequestBody AgentRegisterRequest request) {
        return ApiResponse.ok("注册成功", agentAuthService.register(request));
    }

    @PostMapping("/login")
    public ApiResponse<AgentAuthResponse> login(@Valid @RequestBody AgentLoginRequest request) {
        return ApiResponse.ok("登录成功", agentAuthService.login(request));
    }

    @GetMapping("/me")
    public ApiResponse<AgentProfile> currentAgent(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization) {
        return ApiResponse.ok(agentAuthService.currentAgent(authorization));
    }

    @PostMapping("/logout")
    public ApiResponse<Void> logout() {
        return ApiResponse.ok("已退出登录", null);
    }

    @PutMapping("/profile")
    public ApiResponse<AgentProfile> updateProfile(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @Valid @RequestBody AgentProfileUpdateRequest request) {
        AgentProfile profile = agentAuthService.updateProfile(
                authorization,
                request.nickname(),
                request.age(),
                request.gender(),
                request.occupation(),
                request.interestsJson(),
                request.favoriteGenres(),
                request.dislikedGenres(),
                request.email()
        );
        return ApiResponse.ok("个人资料已更新", profile);
    }
}
