package top.movie.recommendation.adminmoduel.entity;

import lombok.Data;
import java.time.LocalDateTime;

/**
 * 管理员实体类，对应 Admin 表
 */
@Data
public class Admin {
    private Integer id;
    private String username;
    private String password;
    private String email;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private Integer roleId;
}
