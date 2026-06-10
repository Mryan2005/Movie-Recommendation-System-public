package top.movie.recommendation.portalmodule.model;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class MovieComment {
    private Integer id;
    private Integer userId;
    private Integer movieId;
    private Integer rating;
    private String content;
    private Boolean isBlocked;
    private LocalDateTime createdAt;

    // transient: populated from user table
    private String username;
    private String nickname;

    // transient: populated by aggregate query
    private Integer likesCount;
    private Boolean likedByCurrentUser;
    private String movieTitle;

    // transient: populated from CommentEmotionTag
    private String emotionTag;
    private String sentiment;
}
