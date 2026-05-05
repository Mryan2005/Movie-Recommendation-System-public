package top.movie.recommendation.adminmoduel.entity;

import lombok.Data;

/**
 * 影视实体类，对应 Movie 表
 */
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
}
