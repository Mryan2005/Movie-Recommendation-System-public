package top.movie.recommendation.adminmoduel.entity;

import lombok.Data;

/**
 * 管理员角色关联表
 */
@Data
public class AdminRoleRelation {
    private Integer id;
    private Integer adminId;
    private Integer roleId;
}
