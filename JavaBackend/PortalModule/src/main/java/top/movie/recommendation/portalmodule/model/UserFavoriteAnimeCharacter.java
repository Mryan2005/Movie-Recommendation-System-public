package top.movie.recommendation.portalmodule.model;

import lombok.Data;

@Data
public class UserFavoriteAnimeCharacter {
    private Integer userId;
    private Integer animeCharacterId;
}
