package top.movie.recommendation.portalmodule.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record MovieCommentRequest(
        @NotNull(message = "评分不能为空")
        @Min(value = 1, message = "评分最低为1")
        @Max(value = 5, message = "评分最高为5")
        Integer rating,

        @NotBlank(message = "评论内容不能为空")
        @Size(max = 5000, message = "评论内容不能超过 5000 个字符")
        String content
) {
}
