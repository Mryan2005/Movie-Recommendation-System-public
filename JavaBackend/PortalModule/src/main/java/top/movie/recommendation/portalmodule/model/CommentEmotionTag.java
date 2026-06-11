package top.movie.recommendation.portalmodule.model;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 评论情感分类标签 — 映射 comment_emotion_tag 表。
 */
@Data
public class CommentEmotionTag {

    private Integer id;
    private Integer commentId;
    /** "movie" 或 "character" */
    private String commentType;
    /** positive / neutral / negative */
    private String sentiment;
    /** 最多3个情感/偏好标签，逗号分隔，如"热血,角色厨,剧情党" */
    private String emotionCategory;
    /** 置信度 0~1 */
    private Double confidence;
    /** DeepSeek API 原始响应 JSON */
    private String rawResponse;
    private LocalDateTime createdAt;
}
