package top.movie.recommendation.portalmodule.enums;

/**
 * 用户评论情感分类 — 8 类偏好标签。
 * 用于 DeepSeek 情感分析结果映射。
 */
public enum EmotionCategory {

    感动("喜欢催泪剧情"),
    热血("喜欢燃向作品"),
    欢乐("喜欢轻松搞笑"),
    浪漫("喜欢恋爱题材"),
    悬疑("喜欢推理烧脑"),
    恐怖("喜欢惊悚元素"),
    治愈("喜欢温馨日常"),
    黑暗("喜欢压抑深刻作品");

    private final String description;

    EmotionCategory(String description) {
        this.description = description;
    }

    public String getDescription() {
        return description;
    }

    /** 根据中文类别名查找枚举，找不到返回 null */
    public static EmotionCategory fromLabel(String label) {
        if (label == null || label.isBlank()) {
            return null;
        }
        for (EmotionCategory c : values()) {
            if (c.name().equals(label.trim())) {
                return c;
            }
        }
        return null;
    }
}
