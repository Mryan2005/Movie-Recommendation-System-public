package top.movie.recommendation.portalmodule.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record UserSettingsRequest(
        @Pattern(regexp = "^(?=.*[a-zA-Z])[a-zA-Z0-9_]+$",
                 message = "用户名只能包含英文字母、数字和下划线，且不能为纯数字")
        @Size(min = 3, max = 30, message = "用户名长度3-30位")
        String username,

        @Size(max = 255, message = "昵称不能超过 255 个字符")
        String nickname,

        @Email(message = "邮箱格式不正确")
        @Size(max = 255, message = "邮箱不能超过 255 个字符")
        String email,

        @Min(value = 0, message = "性别取值不合法")
        @Max(value = 2, message = "性别取值不合法")
        Integer sex,

        @Min(value = 0, message = "年龄取值不合法")
        @Max(value = 150, message = "年龄取值不合法")
        Integer age,

        @Size(max = 2048, message = "头像地址过长")
        String avatar,

        @Size(max = 1024, message = "城市名称过长")
        String city,

        @Size(max = 2048, message = "个性签名过长")
        String personalSignature,

        @Size(max = 4000, message = "个人介绍过长")
        String selfIntroduction,

        @Size(max = 500, message = "喜欢的电影题材过长")
        String favoriteGenres,

        @Size(max = 500, message = "不喜欢的电影题材过长")
        String dislikedGenres,

        Boolean isPublic,

        Boolean useForRecommendation
) {
}
