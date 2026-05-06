package top.movie.recommendation.portalmodule.model;

import lombok.Data;

@Data
public class MovieAndAnimeCharacter {
    private Integer movieId;
    private Integer animeCharacterId;
    private String cvName;
}
