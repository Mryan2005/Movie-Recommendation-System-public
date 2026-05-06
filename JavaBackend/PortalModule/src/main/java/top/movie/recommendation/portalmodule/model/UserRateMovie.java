package top.movie.recommendation.portalmodule.model;

import lombok.Data;

@Data
public class UserRateMovie {
    private Integer userId;
    private Integer movieId;
    private Integer rating;
    private String rationale;
    private Boolean isBlocked;
}
