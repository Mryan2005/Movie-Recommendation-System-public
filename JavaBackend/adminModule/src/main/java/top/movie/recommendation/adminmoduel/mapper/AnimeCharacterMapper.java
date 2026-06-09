package top.movie.recommendation.adminmoduel.mapper;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import top.movie.recommendation.adminmoduel.entity.AnimeCharacter;

import java.util.List;

@Mapper
public interface AnimeCharacterMapper {

    @Select("SELECT * FROM AnimeCharacter ORDER BY id DESC")
    List<AnimeCharacter> findAll();

    @Select("SELECT * FROM AnimeCharacter WHERE id = #{id}")
    AnimeCharacter findById(@Param("id") Integer id);

    @Insert("INSERT IGNORE INTO AnimeCharacter (character_url, name, attributes, content, image_url) " +
            "VALUES (#{characterUrl}, #{name}, #{attributes}, #{content}, #{imageUrl})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insertAnimeCharacter(AnimeCharacter character);

    @Update("UPDATE AnimeCharacter SET character_url = #{characterUrl}, name = #{name}, attributes = #{attributes}, " +
            "content = #{content}, image_url = #{imageUrl} WHERE id = #{id}")
    int updateAnimeCharacter(AnimeCharacter character);

    @Delete("DELETE FROM AnimeCharacter WHERE id = #{id}")
    int deleteById(@Param("id") Integer id);

    @Select("SELECT * FROM AnimeCharacter ORDER BY id DESC LIMIT #{offset}, #{limit}")
    List<AnimeCharacter> findPage(@Param("offset") int offset, @Param("limit") int limit);

    @Select("SELECT COUNT(*) FROM AnimeCharacter")
    int countAll();

    @Select("SELECT COUNT(*) FROM AnimeCharacter WHERE name LIKE CONCAT('%', #{keyword}, '%')")
    int countByName(@Param("keyword") String keyword);

    @Select("SELECT * FROM AnimeCharacter WHERE name LIKE CONCAT('%', #{keyword}, '%') ORDER BY id DESC LIMIT #{offset}, #{limit}")
    List<AnimeCharacter> searchByName(@Param("keyword") String keyword, @Param("offset") int offset, @Param("limit") int limit);

    @Delete("<script>DELETE FROM AnimeCharacter WHERE id IN <foreach collection='ids' item='id' open='(' separator=',' close=')'>#{id}</foreach></script>")
    int deleteByIds(@Param("ids") List<Integer> ids);

    @Delete("<script>DELETE FROM UserRateAnimeCharacter WHERE anime_character_id IN <foreach collection='ids' item='id' open='(' separator=',' close=')'>#{id}</foreach></script>")
    int deleteRatingRefs(@Param("ids") List<Integer> ids);

    @Delete("<script>DELETE FROM MovieAndAnimeCharacter WHERE anime_character_id IN <foreach collection='ids' item='id' open='(' separator=',' close=')'>#{id}</foreach></script>")
    int deleteMovieRefs(@Param("ids") List<Integer> ids);
}
