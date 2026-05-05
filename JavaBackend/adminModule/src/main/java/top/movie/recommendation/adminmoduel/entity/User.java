package top.movie.recommendation.adminmoduel.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 用户实体类，对应 User 表
 */
@Data
public class User {
    private Integer id;
    private String username;
    private String nickname;
    private String password;
    private String email;
    private Integer sex;
    private Integer age;
    private String avatar;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private String city;
    private String personalSignature;
    private Boolean isDeleted;
    private String selfIntroduction;
}
