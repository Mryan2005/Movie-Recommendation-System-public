package top.movie.recommendation.portalmodule.model;

import lombok.Data;
import java.time.LocalDateTime;

@Data
public class CharacterComment {
    private Integer id;
    private Integer userId;
    private Integer characterId;
    private Integer rating;
    private String content;
    private Boolean isBlocked;
    private LocalDateTime createdAt;
    private String username;
    private String nickname;
    private Integer likesCount;
    private Boolean likedByCurrentUser;

    // transient: populated from CommentEmotionTag
    private String emotionTag;
    private String sentiment;
}
