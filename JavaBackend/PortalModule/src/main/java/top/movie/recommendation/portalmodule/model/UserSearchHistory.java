package top.movie.recommendation.portalmodule.model;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class UserSearchHistory {
    private Integer id;
    private Integer userId;
    private String keyword;
    private LocalDateTime searchTime;
}
