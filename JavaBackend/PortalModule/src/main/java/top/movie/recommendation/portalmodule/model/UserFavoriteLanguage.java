package top.movie.recommendation.portalmodule.model;

import lombok.Data;

@Data
public class UserFavoriteLanguage {
    private Integer id;
    private Integer userId;
    private String name;
    private String imageUrl;
}
