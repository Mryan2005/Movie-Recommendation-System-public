package top.movie.recommendation.portalmodule.model;

import lombok.Data;

@Data
public class UserRateAnimeCharacter {
    private Integer userId;
    private Integer animeCharacterId;
    private Integer rating;
    private String rationale;
    private Boolean isBlocked;
}
