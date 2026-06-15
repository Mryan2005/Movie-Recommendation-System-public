package top.movie.recommendation.portalmodule.model;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class ContentFeedback {
    private Integer id;
    private Integer userId;
    private String targetType;
    private Integer targetId;
    private String targetName;
    private String content;
    private Integer status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private Integer resolvedBy;
    private LocalDateTime resolvedAt;

    // transient: populated from user table
    private String username;
    private String nickname;
}
