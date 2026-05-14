package top.movie.recommendation.portalmodule.model;

import lombok.Data;

@Data
public class UserCustomMovie {
    private Integer id;
    private Integer userId;
    private String title;
    private String genre;
    private String language;
    private String type;
    private String director;
    private String summary;
    private String year;
    private String imageUrl;
}
