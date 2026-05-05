package top.movie.recommendation.adminmoduel.dto;

import lombok.Data;

@Data
public class AdminAnimeCharacterRatingRecord {
    private Integer userId;
    private String username;
    private Integer animeCharacterId;
    private String characterName;
    private Integer rating;
    private String rationale;
    private Boolean isBlocked;
}
