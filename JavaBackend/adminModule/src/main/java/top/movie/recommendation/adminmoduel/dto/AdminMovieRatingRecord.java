package top.movie.recommendation.adminmoduel.dto;

import lombok.Data;

@Data
public class AdminMovieRatingRecord {
    private Integer userId;
    private String username;
    private Integer movieId;
    private String movieTitle;
    private Integer rating;
    private String rationale;
    private Boolean isBlocked;
}
