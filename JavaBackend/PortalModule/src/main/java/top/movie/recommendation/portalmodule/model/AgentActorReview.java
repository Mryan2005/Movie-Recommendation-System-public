package top.movie.recommendation.portalmodule.model;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class AgentActorReview {

    private Integer id;
    private Integer agentId;
    private Integer actorId;
    private String content;
    private LocalDateTime createdAt;
}
