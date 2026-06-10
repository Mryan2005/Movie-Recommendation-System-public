package top.movie.recommendation.portalmodule.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

/**
 * DeepSeek API (OpenAI-compatible) 响应 DTO。
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record DeepSeekResponse(
        String id,
        String object,
        Long created,
        String model,
        List<Choice> choices,
        Usage usage
) {

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Choice(
            int index,
            Message message,
            @JsonProperty("finish_reason") String finishReason
    ) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Message(
            String role,
            String content,
            @JsonProperty("reasoning_content") String reasoningContent
    ) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Usage(
            @JsonProperty("prompt_tokens") int promptTokens,
            @JsonProperty("completion_tokens") int completionTokens,
            @JsonProperty("total_tokens") int totalTokens
    ) {}

    /**
     * 提取第一个 choice 的有效文本内容。
     * thinking 模式下 content 可能为空，回退到 reasoning_content。
     */
    public String firstContent() {
        if (choices != null && !choices.isEmpty()) {
            Message msg = choices.get(0).message();
            if (msg != null) {
                String c = msg.content();
                if (c != null && !c.isBlank()) return c;
                return msg.reasoningContent();
            }
        }
        return null;
    }

    /** 检查输出是否因 max_tokens 不足而被截断 */
    public boolean isTruncated() {
        if (choices != null && !choices.isEmpty()) {
            return "length".equals(choices.get(0).finishReason());
        }
        return false;
    }
}
