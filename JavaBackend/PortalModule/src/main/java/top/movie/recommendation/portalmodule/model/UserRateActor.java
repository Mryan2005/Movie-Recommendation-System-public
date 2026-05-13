package top.movie.recommendation.portalmodule.model;

import lombok.Data;

@Data
public class UserRateActor {
    private Integer userId;
    private Integer actorId;
    private Integer rating;
    private String rationale;
    private Boolean isBlocked;
}
