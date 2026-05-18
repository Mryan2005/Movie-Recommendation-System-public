package top.movie.recommendation.portalmodule.model;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class UserMovieList {
    private Integer id;
    private Integer userId;
    private String name;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
