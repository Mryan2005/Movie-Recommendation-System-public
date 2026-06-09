package top.movie.recommendation.portalmodule.model;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class AgentFavoriteMovie {

    private Integer agentId;
    private Integer movieId;
    private LocalDateTime createdAt;
}
