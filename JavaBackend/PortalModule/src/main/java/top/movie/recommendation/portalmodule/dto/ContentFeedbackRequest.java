package top.movie.recommendation.portalmodule.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ContentFeedbackRequest(
        @NotNull(message = "目标ID不能为空")
        Integer targetId,

        @NotBlank(message = "目标类型不能为空")
        String targetType,

        @NotBlank(message = "目标名称不能为空")
        String targetName,

        @NotBlank(message = "纠错内容不能为空")
        @Size(max = 2000, message = "纠错内容不能超过 2000 个字符")
        String content
) {
}
