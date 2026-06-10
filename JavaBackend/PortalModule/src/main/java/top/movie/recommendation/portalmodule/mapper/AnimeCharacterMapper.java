package top.movie.recommendation.portalmodule.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import top.movie.recommendation.portalmodule.model.AnimeCharacter;
import top.movie.recommendation.portalmodule.model.Movie;

import java.util.List;

@Mapper
public interface AnimeCharacterMapper {

    @Select("SELECT * FROM `AnimeCharacter` WHERE id = #{id}")
    AnimeCharacter findById(@Param("id") Integer id);

    @Select("SELECT * FROM `AnimeCharacter` ORDER BY id DESC LIMIT #{limit} OFFSET #{offset}")
    List<AnimeCharacter> findPage(@Param("offset") int offset, @Param("limit") int limit);

    @Select("SELECT COUNT(*) FROM `AnimeCharacter`")
    long countAll();

    @Select("SELECT * FROM `AnimeCharacter` WHERE name LIKE CONCAT('%', #{keyword}, '%') ORDER BY id DESC LIMIT #{limit} OFFSET #{offset}")
    List<AnimeCharacter> searchByName(@Param("keyword") String keyword, @Param("offset") int offset, @Param("limit") int limit);

    @Select("SELECT COUNT(*) FROM `AnimeCharacter` WHERE name LIKE CONCAT('%', #{keyword}, '%')")
    long countByKeyword(@Param("keyword") String keyword);

    @Select("""
            <script>
            SELECT id FROM `AnimeCharacter`
            WHERE id IN
            <foreach collection="ids" item="id" open="(" separator="," close=")">
                #{id}
            </foreach>
            </script>
            """)
    List<Integer> findExistingIds(@Param("ids") List<Integer> ids);

    @Select("""
            SELECT c.* FROM `UserFavoriteAnimeCharacter` ufac
            JOIN `AnimeCharacter` c ON c.id = ufac.anime_character_id
            WHERE ufac.user_id = #{userId}
            ORDER BY ufac.anime_character_id DESC
            """)
    List<AnimeCharacter> findFavoritesByUserId(@Param("userId") Integer userId);

    @Select("""
            SELECT m.id, m.title FROM `MovieAndAnimeCharacter` mac
            JOIN `Movie` m ON m.id = mac.movie_id
            WHERE mac.anime_character_id = #{characterId}
            LIMIT 1
            """)
    Movie findLinkedMovie(@Param("characterId") Integer characterId);

    @Select("""
            SELECT m.id, m.title FROM `MovieAndAnimeCharacter` mac
            JOIN `Movie` m ON m.id = mac.movie_id
            WHERE mac.anime_character_id = #{characterId}
            ORDER BY m.id
            """)
    List<Movie> findLinkedMovies(@Param("characterId") Integer characterId);

    @Select("""
            SELECT ac.* FROM `MovieAndAnimeCharacter` mac
            JOIN `AnimeCharacter` ac ON ac.id = mac.anime_character_id
            WHERE mac.movie_id = #{movieId}
            ORDER BY ac.id
            """)
    List<AnimeCharacter> findByMovieId(@Param("movieId") Integer movieId);
}
