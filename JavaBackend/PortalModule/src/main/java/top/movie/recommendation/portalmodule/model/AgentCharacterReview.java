package top.movie.recommendation.portalmodule.model;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class AgentCharacterReview {

    private Integer id;
    private Integer agentId;
    private Integer characterId;
    private String content;
    private LocalDateTime createdAt;
}
