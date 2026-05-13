package top.movie.recommendation.portalmodule.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ChangePasswordRequest(
        @NotBlank(message = "原密码不能为空")
        String currentPassword,

        @NotBlank(message = "新密码不能为空")
        @Size(min = 8, max = 72, message = "新密码长度需要在 8 到 72 个字符之间")
        String newPassword,

        @NotBlank(message = "确认密码不能为空")
        String confirmPassword
) {
}
