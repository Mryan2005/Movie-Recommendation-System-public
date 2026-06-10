package top.movie.recommendation.adminmoduel.entity;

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

    // transient: from join
    private String username;
    private String nickname;
    private String movieTitle;
    private Integer likesCount;
    private Boolean isBlocked;
}
