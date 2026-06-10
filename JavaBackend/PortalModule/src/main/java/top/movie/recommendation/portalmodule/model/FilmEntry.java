package top.movie.recommendation.portalmodule.model;

import lombok.Data;

@Data
public class FilmEntry {
    private Integer movieId;
    private String title;
    private String year;
    private String role;
    private String posterImageUrl;
}
