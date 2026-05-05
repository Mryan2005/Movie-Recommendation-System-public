package top.movie.recommendation.adminmoduel.entity;

import lombok.Data;

/**
 * 演员实体类，对应 Actor 表
 */
@Data
public class Actor {
    private Integer id;
    private String name;
    private String introduction;
    private String imageUrl;
}
