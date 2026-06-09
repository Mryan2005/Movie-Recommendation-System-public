package top.movie.recommendation.portalmodule.model;

import lombok.Data;

@Data
public class AnimeCharacter {
    private Integer id;
    private String characterUrl;
    private String name;
    private String attributes;
    private String content;
    private String imageUrl;

    // transient: populated from MovieAndAnimeCharacter join
    private Integer movieId;
    private String movieTitle;
}
