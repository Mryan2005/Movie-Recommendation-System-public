package top.movie.recommendation.portalmodule.dto.agent;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AgentRegisterRequest(
        @NotBlank(message = "用户名不能为空")
        String username,

        @NotBlank(message = "密码不能为空")
        @Size(min = 8, max = 72, message = "密码长度需要在 8 到 72 个字符之间")
        String password,

        @Size(max = 128, message = "昵称不能超过 128 个字符")
        String nickname,

        Integer age,
        Integer gender,

        @Size(max = 128, message = "职业不能超过 128 个字符")
        String occupation,

        String interestsJson
) {
}
