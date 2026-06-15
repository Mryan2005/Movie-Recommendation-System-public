package top.movie.recommendation.portalmodule.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        @NotBlank(message = "用户名不能为空")
        @Size(min = 3, max = 32, message = "用户名长度需要在 3 到 32 个字符之间")
        @Pattern(regexp = "^[A-Za-z0-9_\\u4e00-\\u9fa5-]+$", message = "用户名只能包含中文、字母、数字、下划线或连字符")
        String username,

        @NotBlank(message = "邮箱不能为空")
        @Email(message = "邮箱格式不正确")
        String email,

        @NotBlank(message = "密码不能为空")
        @Size(min = 8, max = 72, message = "密码长度需要在 8 到 72 个字符之间")
        String password,

        @NotBlank(message = "确认密码不能为空")
        String confirmPassword,

        @Size(max = 255, message = "昵称不能超过 255 个字符")
        String nickname,

        @Size(max = 500, message = "喜欢的电影题材过长")
        String favoriteGenres,

        @Size(max = 500, message = "不喜欢的电影题材过长")
        String dislikedGenres,

        java.util.List<Integer> favoriteActorIds,

        java.util.List<Integer> favoriteRoleIds
) {
}
