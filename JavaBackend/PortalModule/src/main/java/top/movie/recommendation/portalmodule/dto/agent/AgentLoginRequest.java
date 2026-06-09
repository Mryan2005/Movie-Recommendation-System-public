package top.movie.recommendation.portalmodule.dto.agent;

import jakarta.validation.constraints.NotBlank;

public record AgentLoginRequest(

        @NotBlank(message = "账号不能为空")
        String username,

        @NotBlank(message = "密码不能为空")
        String password,

        boolean remember
) {
}
