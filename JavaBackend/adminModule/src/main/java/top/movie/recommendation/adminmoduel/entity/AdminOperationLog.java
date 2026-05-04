package top.movie.recommendation.adminmoduel.entity;

import lombok.Data;
import java.time.LocalDateTime;

/**
 * 管理员操作日志表
 */
@Data
public class AdminOperationLog {
    private Integer id;
    private Integer adminId;
    private String operation;
    private LocalDateTime timestamp;
}
