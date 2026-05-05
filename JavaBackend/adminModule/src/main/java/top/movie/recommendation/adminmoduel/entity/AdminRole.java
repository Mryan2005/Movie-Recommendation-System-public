package top.movie.recommendation.adminmoduel.entity;

import lombok.Data;

/**
 * 管理员角色表
 */
@Data
public class AdminRole {
    private Integer id;
    private String name;
    private String description;
}
