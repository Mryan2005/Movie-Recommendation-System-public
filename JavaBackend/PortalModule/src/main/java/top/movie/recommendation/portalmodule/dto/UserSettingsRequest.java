package top.movie.recommendation.portalmodule.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

public record UserSettingsRequest(
        @Size(max = 255, message = "昵称不能超过 255 个字符")
        String nickname,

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
        String selfIntroduction
) {
}
