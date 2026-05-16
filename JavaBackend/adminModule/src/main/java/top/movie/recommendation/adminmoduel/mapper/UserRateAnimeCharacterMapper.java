package top.movie.recommendation.adminmoduel.mapper;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import top.movie.recommendation.adminmoduel.dto.AdminAnimeCharacterRatingRecord;

import java.util.List;

@Mapper
public interface UserRateAnimeCharacterMapper {

    @Select("SELECT urc.user_id, u.username, urc.anime_character_id, ac.name AS characterName, " +
            "urc.rating, urc.rationale, urc.isBlocked " +
            "FROM UserRateAnimeCharacter urc " +
            "INNER JOIN User u ON u.id = urc.user_id " +
            "INNER JOIN AnimeCharacter ac ON ac.id = urc.anime_character_id " +
            "ORDER BY urc.anime_character_id DESC")
    List<AdminAnimeCharacterRatingRecord> findAll();

    @Select("SELECT urc.user_id, u.username, urc.anime_character_id, ac.name AS characterName, " +
            "urc.rating, urc.rationale, urc.isBlocked " +
            "FROM UserRateAnimeCharacter urc " +
            "INNER JOIN User u ON u.id = urc.user_id " +
            "INNER JOIN AnimeCharacter ac ON ac.id = urc.anime_character_id " +
            "ORDER BY urc.anime_character_id DESC LIMIT #{offset}, #{limit}")
    List<AdminAnimeCharacterRatingRecord> findPage(@Param("offset") int offset, @Param("limit") int limit);

    @Select("SELECT COUNT(*) FROM UserRateAnimeCharacter")
    int countAll();

    @Delete("DELETE FROM UserRateAnimeCharacter WHERE user_id = #{userId} AND anime_character_id = #{animeCharacterId}")
    int deleteByCompositeKey(@Param("userId") Integer userId, @Param("animeCharacterId") Integer animeCharacterId);

    @Update("UPDATE UserRateAnimeCharacter SET isBlocked = #{isBlocked} " +
            "WHERE user_id = #{userId} AND anime_character_id = #{animeCharacterId}")
    int updateBlocked(@Param("userId") Integer userId,
                      @Param("animeCharacterId") Integer animeCharacterId,
                      @Param("isBlocked") Boolean isBlocked);
}
