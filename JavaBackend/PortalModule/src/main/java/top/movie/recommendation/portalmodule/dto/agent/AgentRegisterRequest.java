package top.movie.recommendation.portalmodule.dto.agent;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AgentRegisterRequest(

        @NotBlank(message = "用户名不能为空")
        @Size(min = 3, max = 32, message = "用户名长度需要在 3 到 32 个字符之间")
        String username,

        @NotBlank(message = "密码不能为空")
        @Size(min = 8, max = 72, message = "密码长度需要在 8 到 72 个字符之间")
        String password,

        @NotBlank(message = "确认密码不能为空")
        String confirmPassword,

        @Size(max = 255, message = "昵称不能超过 255 个字符")
        String nickname
) {
}
