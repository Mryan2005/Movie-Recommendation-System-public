package top.movie.recommendation.portalmodule.model;

import lombok.Data;

@Data
public class UserFavoriteActor {
    private Integer userId;
    private Integer actorId;
}
