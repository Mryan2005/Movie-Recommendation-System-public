package top.movie.recommendation.portalmodule.model;

import lombok.Data;

import java.time.LocalDateTime;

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
    private String favoriteGenres;
    private String dislikedGenres;
    private Boolean isPublic;
    private Boolean useForRecommendation;
}
