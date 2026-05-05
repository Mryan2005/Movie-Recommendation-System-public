package top.movie.recommendation.adminmoduel.entity;

import lombok.Data;

/**
 * 漫画角色实体类，对应 AnimeCharacter 表
 */
@Data
public class AnimeCharacter {
    private Integer id;
    private String characterUrl;
    private String name;
    private String attributes;
    private String content;
    private String imageUrl;
}
