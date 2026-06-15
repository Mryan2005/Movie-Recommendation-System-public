package top.movie.recommendation.portalmodule.dto.agent;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Size;

/**
 * Request DTO for updating an Agent's basic profile information.
 * All fields are optional — only non-null fields will be updated.
 */
public record AgentProfileUpdateRequest(

        @Size(min = 1, max = 50, message = "昵称长度1-50")
        String nickname,

        @Min(value = 10, message = "年龄不能小于10")
        @Max(value = 100, message = "年龄不能大于100")
        Integer age,

        @Min(value = 0, message = "性别取值0/1/2")
        @Max(value = 2, message = "性别取值0/1/2")
        Integer gender,

        @Size(max = 50, message = "职业最长50字")
        String occupation,

        @Size(max = 200, message = "兴趣列表最长200字符")
        String interestsJson,

        @Size(max = 500, message = "喜欢的电影题材过长")
        String favoriteGenres,

        @Size(max = 500, message = "不喜欢的电影题材过长")
        String dislikedGenres,

        @Size(max = 255, message = "邮箱不能超过 255 个字符")
        String email
) {}
