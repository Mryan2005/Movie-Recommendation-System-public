package top.movie.recommendation.portalmodule.model;

import lombok.Data;

@Data
public class UserFavoriteMovie {
    private Integer userId;
    private Integer movieId;
}
