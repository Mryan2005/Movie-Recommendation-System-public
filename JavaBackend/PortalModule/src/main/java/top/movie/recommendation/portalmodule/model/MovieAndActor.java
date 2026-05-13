package top.movie.recommendation.portalmodule.model;

import lombok.Data;

@Data
public class MovieAndActor {
    private Integer movieId;
    private Integer actorId;
    private String type;
    private String role;
    private Integer animeCharacterId;
}
