package top.movie.recommendation.portalmodule.model;

import lombok.Data;

import java.util.List;

@Data
public class Movie {
    private Integer id;
    private String url;
    private String title;
    private String posterImageUrl;
    private String mainType;
    private String synopsis;
    private String celebrities;
    private String director;
    private String writer;
    private String cast;
    private String genre;
    private String countryRegion;
    private String language;
    private Integer seasons;
    private Integer episodes;
    private Integer runtime;
    private String aka;
    private String imdb;
    private String releasePremiere;
    private String movieTags;

    // transient: populated from MovieAndActor + Actor join
    private List<CastMember> castList;
}
