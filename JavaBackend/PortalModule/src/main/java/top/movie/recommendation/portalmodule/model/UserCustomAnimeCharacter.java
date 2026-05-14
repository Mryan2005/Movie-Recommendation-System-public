package top.movie.recommendation.portalmodule.model;

import lombok.Data;

@Data
public class UserCustomAnimeCharacter {
    private Integer id;
    private Integer userId;
    private String name;
    private String source;
    private String traits;
    private String summary;
    private String imageUrl;
}
