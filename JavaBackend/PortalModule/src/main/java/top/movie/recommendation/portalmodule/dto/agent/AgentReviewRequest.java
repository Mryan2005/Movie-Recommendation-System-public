package top.movie.recommendation.portalmodule.dto.agent;

import jakarta.validation.constraints.NotBlank;

public record AgentReviewRequest(
        @NotBlank(message = "评论内容不能为空")
        String content
) {
}
