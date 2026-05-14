package top.movie.recommendation.portalmodule.model;

import lombok.Data;

@Data
public class UserCosplayRole {
    private Integer id;
    private Integer userId;
    private String name;
    private String source;
    private String imageUrl;
}
