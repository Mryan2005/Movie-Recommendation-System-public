package top.movie.recommendation.portalmodule.model;

import lombok.Data;

@Data
public class CastMember {
    private Integer actorId;
    private String name;
    private String role;
    private String imageUrl;
}
