package top.movie.recommendation.portalmodule.model;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class UserMovieListItem {
    private Integer id;
    private Integer userId;
    private Integer listId;
    private Integer movieId;
    private String note;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
