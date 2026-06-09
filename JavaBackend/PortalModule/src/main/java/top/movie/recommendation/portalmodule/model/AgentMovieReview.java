package top.movie.recommendation.portalmodule.model;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class AgentMovieReview {

    private Integer id;
    private Integer agentId;
    private Integer movieId;
    private String content;
    private LocalDateTime createdAt;
}
