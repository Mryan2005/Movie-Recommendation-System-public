package top.movie.recommendation.portalmodule.model;

import lombok.Data;

import java.util.List;

@Data
public class Actor {
    private Integer id;
    private String name;
    private String introduction;
    private String imageUrl;

    // transient: populated from MovieAndActor + Movie join
    private List<FilmEntry> filmList;
}
