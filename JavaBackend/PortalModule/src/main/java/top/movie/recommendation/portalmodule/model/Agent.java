package top.movie.recommendation.portalmodule.model;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class Agent {

    private Integer id;
    private String username;
    private String passwordHash;
    private String nickname;
    private Integer age;
    private Integer gender;
    private String occupation;
    private String interestsJson;
    private String favoriteGenres;
    private String dislikedGenres;
    private String email;
    private String token;
    private Boolean isActive;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
