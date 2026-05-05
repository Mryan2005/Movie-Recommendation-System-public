package top.movie.recommendation.adminmoduel.dto;

import lombok.Data;

@Data
public class AdminActorRatingRecord {
    private Integer userId;
    private String username;
    private Integer actorId;
    private String actorName;
    private Integer rating;
    private String rationale;
    private Boolean isBlocked;
}
