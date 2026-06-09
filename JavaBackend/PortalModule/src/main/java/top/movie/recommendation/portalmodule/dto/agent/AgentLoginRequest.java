package top.movie.recommendation.portalmodule.dto.agent;

import jakarta.validation.constraints.NotBlank;

public record AgentLoginRequest(
        @NotBlank(message = "用户名不能为空")
        String username,

        @NotBlank(message = "密码不能为空")
        String password
) {
}
