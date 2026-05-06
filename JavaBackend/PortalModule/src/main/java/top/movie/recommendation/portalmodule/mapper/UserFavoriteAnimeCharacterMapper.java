package top.movie.recommendation.portalmodule.mapper;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface UserFavoriteAnimeCharacterMapper {

    @Delete("DELETE FROM `UserFavoriteAnimeCharacter` WHERE user_id = #{userId}")
    int deleteByUserId(@Param("userId") Integer userId);

    @Insert("""
            <script>
            INSERT INTO `UserFavoriteAnimeCharacter` (user_id, anime_character_id)
            VALUES
            <foreach collection="characterIds" item="characterId" separator=",">
                (#{userId}, #{characterId})
            </foreach>
            </script>
            """)
    int insertBatch(@Param("userId") Integer userId, @Param("characterIds") List<Integer> characterIds);
}
