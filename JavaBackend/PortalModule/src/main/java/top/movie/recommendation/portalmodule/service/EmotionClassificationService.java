package top.movie.recommendation.portalmodule.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import top.movie.recommendation.portalmodule.dto.DeepSeekResponse;
import top.movie.recommendation.portalmodule.mapper.CommentEmotionTagMapper;
import top.movie.recommendation.portalmodule.model.CommentEmotionTag;

import java.util.*;
import java.util.stream.Collectors;

/**
 * 用户观影偏好分类服务 — 调用 DeepSeek V4 Flash 进行三级标签体系分析。
 *
 * <pre>
 * 一级：情感倾向 — positive / neutral / negative
 * 二级：内容偏好 — 感动 热血 欢乐 浪漫 悬疑 恐怖 治愈 黑暗 冒险 奇幻 科幻 历史 校园 职场 群像
 * 三级：关注因素 — 角色厨 演员厨 声优厨 导演厨 CP党 世界观党 剧情党 画面党 音乐党 考据党 情怀党
 * 动漫增量 — 萌系 御姐控 少女系 男神系 兽耳系 百合向 友情向 成长向
 * </pre>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class EmotionClassificationService {

    private final RestClient deepSeekRestClient;
    private final CommentEmotionTagMapper commentEmotionTagMapper;
    private final ObjectMapper objectMapper;

    @Value("${deepseek.api.model}")
    private String model;

    @Value("${deepseek.api.reasoning-effort:medium}")
    private String reasoningEffort;

    @Value("${deepseek.api.thinking-enabled:false}")
    private boolean thinkingEnabled;

    private static final String SYSTEM_PROMPT = """
            你是一个影视/动漫评论的用户偏好分析器。分析用户评论，输出以下 JSON（不要其他文字）：

            {
              "sentiment": "positive|neutral|negative",
              "emotion": {"类别": 0.0~1.0, ...},
              "preference": {"类别": 0.0~1.0, ...}
            }

            ## 二级标签（内容偏好 emotion）— 最多命中最高的 3 个：
            - 感动：喜欢催泪、亲情、成长类剧情
            - 热血：喜欢战斗、奋斗、逆袭
            - 欢乐：喜欢轻松搞笑内容
            - 浪漫：喜欢恋爱、恋爱喜剧
            - 悬疑：喜欢推理、反转、烧脑
            - 恐怖：喜欢惊悚、猎奇
            - 治愈：喜欢温馨日常
            - 黑暗：喜欢压抑、现实、人性探讨
            - 冒险：喜欢探索未知世界
            - 奇幻：喜欢魔法、异世界、超自然
            - 科幻：喜欢未来科技、AI、太空
            - 历史：喜欢历史题材
            - 校园：喜欢青春校园故事
            - 职场：喜欢职场成长故事
            - 群像：喜欢多角色群像剧

            ## 三级标签（关注因素 preference）— 最多命中最高的 3 个：
            - 角色厨：主要因为角色而观看
            - 演员厨：主要因为演员而观看
            - 声优厨：主要因为配音演员而观看
            - 导演厨：因导演作品而观看
            - CP党：关注角色关系与感情线
            - 世界观党：重视设定与世界观
            - 剧情党：重视故事本身
            - 画面党：重视摄影、画风、特效
            - 音乐党：重视OST、配乐
            - 考据党：喜欢历史、设定细节
            - 情怀党：因童年回忆或IP情怀观看

            ## 动漫特化（仅 character 类评论命中，也放入 preference）：
            - 萌系：喜欢可爱角色
            - 御姐控：偏好成熟女性角色
            - 少女系：偏好少女角色
            - 男神系：偏好男性角色
            - 兽耳系：偏好兽耳角色
            - 百合向：喜欢女性角色关系
            - 友情向：喜欢伙伴羁绊
            - 成长向：喜欢角色成长

            规则：
            1. 必须至少命中 1 个标签（emotion 或 preference 至少有一个非空），不要返回全空对象
            2. 只命中有明确信号（≥0.3 才输出），不要强行匹配
            3. 每级最多 3 个标签，按 confidence 降序
            4. 只返回 JSON，不要 markdown 包裹，不要输出任何解释文字
            """;

    /** thinking 模式会消耗大量 token，需要足够预算保证 JSON 完整输出 */
    private static final int MAX_TOKENS = 4000;

    public void classifyMovie(Integer commentId, String content) {
        classify(commentId, "movie", content);
    }

    public void classifyCharacter(Integer commentId, String content) {
        classify(commentId, "character", content);
    }

    @SuppressWarnings("unchecked")
    private void classify(Integer commentId, String commentType, String content) {
        if (content == null || content.isBlank()) {
            log.debug("评论内容为空，跳过分类 commentId={}", commentId);
            return;
        }
        if (content.length() > 2000) {
            content = content.substring(0, 2000);
        }

        String rawResponse = null;
        try {
            // 1. 调用 DeepSeek API（含 reasoning_effort / thinking 配置）
            Map<String, Object> requestBody = new LinkedHashMap<>();
            requestBody.put("model", model);
            requestBody.put("messages", List.of(
                    Map.of("role", "system", "content", SYSTEM_PROMPT),
                    Map.of("role", "user", "content", content)
            ));
            requestBody.put("temperature", 0.1);
            requestBody.put("max_tokens", MAX_TOKENS);
            requestBody.put("reasoning_effort", reasoningEffort);
            if (thinkingEnabled) {
                requestBody.put("thinking", Map.of("type", "enabled"));
            }

            DeepSeekResponse response = deepSeekRestClient.post()
                    .uri("/v1/chat/completions")
                    .body(requestBody)
                    .retrieve()
                    .body(DeepSeekResponse.class);

            if (response == null || response.firstContent() == null) {
                log.warn("DeepSeek 返回空响应 commentId={}", commentId);
                return;
            }
            if (response.isTruncated()) {
                log.warn("DeepSeek 输出被截断（max_tokens 不足），建议增大 max_tokens commentId={}", commentId);
            }

            rawResponse = objectMapper.writeValueAsString(response);

            // 2. 解析三级 JSON（去除 think + markdown，提取最外层 JSON）
            String contentJson = response.firstContent();
            if (contentJson == null || contentJson.isBlank()) {
                log.warn("DeepSeek 返回空内容 commentId={}", commentId);
                return;
            }
            // 去除 <think>...</think> 思考链，只保留最终输出
            contentJson = contentJson.replaceAll("(?s)<think>.*?</think>", "").trim();
            if (contentJson.startsWith("```")) {
                contentJson = contentJson.replaceAll("```json\\s*", "")
                                         .replaceAll("```\\s*", "")
                                         .trim();
            }
            // 智能提取 JSON 对象：找到第一个 { 和最后一个 }
            int jsonStart = contentJson.indexOf('{');
            int jsonEnd = contentJson.lastIndexOf('}');
            if (jsonStart >= 0 && jsonEnd > jsonStart) {
                contentJson = contentJson.substring(jsonStart, jsonEnd + 1);
            }
            if (contentJson.isBlank()) {
                log.warn("DeepSeek 返回内容去除 think/markdown 后为空 commentId={}", commentId);
                return;
            }

            log.debug("DeepSeek parsed content (first 500 chars): {}", contentJson.substring(0, Math.min(500, contentJson.length())));

            Map<String, Object> parsed;
            try {
                parsed = objectMapper.readValue(contentJson, new TypeReference<>() {});
            } catch (Exception parseEx) {
                log.error("JSON 解析失败（可能被截断）commentId={}: {}", commentId, parseEx.getMessage());
                // 保存原始响应用于排查
                CommentEmotionTag tag = new CommentEmotionTag();
                tag.setCommentId(commentId);
                tag.setCommentType(commentType);
                tag.setSentiment("error");
                tag.setEmotionCategory("解析失败");
                tag.setConfidence(0.0);
                tag.setRawResponse(rawResponse);
                commentEmotionTagMapper.insert(tag);
                return;
            }

            String sentiment = (String) parsed.getOrDefault("sentiment", "neutral");
            Map<String, Object> emotionMap = (Map<String, Object>) parsed.get("emotion");
            Map<String, Object> preferenceMap = (Map<String, Object>) parsed.get("preference");

            // 3. 合并所有标签，找出最高置信度的作为主标签
            Map<String, Double> allTags = new LinkedHashMap<>();
            if (emotionMap != null) {
                emotionMap.forEach((k, v) -> allTags.put(k, toDouble(v)));
            }
            if (preferenceMap != null) {
                preferenceMap.forEach((k, v) -> allTags.put(k, toDouble(v)));
            }

            if (allTags.isEmpty()) {
                // 无标签时用 sentiment 作为降级标签
                String fallbackTag = switch (sentiment) {
                    case "positive" -> "好评";
                    case "negative" -> "差评";
                    default -> "中性";
                };
                log.warn("DeepSeek 未命中任何标签 commentId={} sentiment={} parsed={}",
                        commentId, sentiment, contentJson.substring(0, Math.min(300, contentJson.length())));
                CommentEmotionTag tag = new CommentEmotionTag();
                tag.setCommentId(commentId);
                tag.setCommentType(commentType);
                tag.setSentiment(sentiment);
                tag.setEmotionCategory(fallbackTag);
                tag.setConfidence(0.5);
                tag.setRawResponse(rawResponse);
                commentEmotionTagMapper.insert(tag);
                return;
            }

            // 取置信度最高的 3 个标签，用逗号拼接
            String topCategories = allTags.entrySet().stream()
                    .sorted(Map.Entry.<String, Double>comparingByValue().reversed())
                    .limit(3)
                    .map(Map.Entry::getKey)
                    .collect(Collectors.joining(","));
            double avgConfidence = allTags.entrySet().stream()
                    .sorted(Map.Entry.<String, Double>comparingByValue().reversed())
                    .limit(3)
                    .mapToDouble(Map.Entry::getValue)
                    .average()
                    .orElse(0.0);

            // 4. 持久化（emotion_category 存逗号分隔的多标签）
            CommentEmotionTag tag = new CommentEmotionTag();
            tag.setCommentId(commentId);
            tag.setCommentType(commentType);
            tag.setSentiment(sentiment);
            tag.setEmotionCategory(topCategories);
            tag.setConfidence(avgConfidence);
            tag.setRawResponse(rawResponse);
            commentEmotionTagMapper.insert(tag);

            log.info("偏好分类完成 commentId={} type={} sentiment={} categories={} confidence={}",
                    commentId, commentType, sentiment, topCategories, avgConfidence);

        } catch (Exception e) {
            log.error("偏好分类失败 commentId={} type={}: {}", commentId, commentType, e.getMessage(), e);
            if (rawResponse != null) {
                try {
                    CommentEmotionTag tag = new CommentEmotionTag();
                    tag.setCommentId(commentId);
                    tag.setCommentType(commentType);
                    tag.setSentiment("unknown");
                    tag.setEmotionCategory("未知");
                    tag.setConfidence(0.0);
                    tag.setRawResponse(rawResponse);
                    commentEmotionTagMapper.insert(tag);
                } catch (Exception ignored) {}
            }
        }
    }

    private static double toDouble(Object v) {
        if (v instanceof Number n) return n.doubleValue();
        if (v instanceof String s) {
            try { return Double.parseDouble(s); } catch (NumberFormatException ignored) {}
        }
        return 0.0;
    }

    /**
     * 从 raw_response 中解析出完整标签映射（供前端展示用）。
     */
    @SuppressWarnings("unchecked")
    public Map<String, Object> parseTagsFromRaw(String rawResponse) {
        if (rawResponse == null || rawResponse.isBlank()) return Map.of();
        try {
            DeepSeekResponse resp = objectMapper.readValue(rawResponse, DeepSeekResponse.class);
            String json = resp.firstContent().trim();
            if (json.startsWith("```")) {
                json = json.replaceAll("```json\\s*", "").replaceAll("```\\s*", "").trim();
            }
            return objectMapper.readValue(json, new TypeReference<>() {});
        } catch (Exception e) {
            return Map.of();
        }
    }
}
