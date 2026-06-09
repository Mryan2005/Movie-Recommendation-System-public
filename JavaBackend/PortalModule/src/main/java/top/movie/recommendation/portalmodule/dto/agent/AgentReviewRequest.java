package top.movie.recommendation.portalmodule.dto.agent;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AgentReviewRequest(

        @NotBlank(message = "评论内容不能为空")
        @Size(max = 5000, message = "评论内容不能超过 5000 个字符")
        String content
) {
}
