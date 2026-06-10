package top.movie.recommendation.portalmodule.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import top.movie.recommendation.portalmodule.model.Actor;
import top.movie.recommendation.portalmodule.model.FilmEntry;

import java.util.List;

@Mapper
public interface ActorMapper {

    @Select("SELECT * FROM `Actor` WHERE id = #{id}")
    Actor findById(@Param("id") Integer id);

    @Select("SELECT * FROM `Actor` ORDER BY id DESC LIMIT #{limit} OFFSET #{offset}")
    List<Actor> findPage(@Param("offset") int offset, @Param("limit") int limit);

    @Select("SELECT COUNT(*) FROM `Actor`")
    long countAll();

    @Select("SELECT * FROM `Actor` WHERE name LIKE CONCAT('%', #{keyword}, '%') ORDER BY id DESC LIMIT #{limit} OFFSET #{offset}")
    List<Actor> searchByName(@Param("keyword") String keyword, @Param("offset") int offset, @Param("limit") int limit);

    @Select("SELECT COUNT(*) FROM `Actor` WHERE name LIKE CONCAT('%', #{keyword}, '%')")
    long countByKeyword(@Param("keyword") String keyword);

    @Select("""
            <script>
            SELECT id FROM `Actor`
            WHERE id IN
            <foreach collection="ids" item="id" open="(" separator="," close=")">
                #{id}
            </foreach>
            </script>
            """)
    List<Integer> findExistingIds(@Param("ids") List<Integer> ids);

    @Select("""
            SELECT a.* FROM `UserFavoriteActor` ufa
            JOIN `Actor` a ON a.id = ufa.actor_id
            WHERE ufa.user_id = #{userId}
            ORDER BY ufa.actor_id DESC
            """)
    List<Actor> findFavoritesByUserId(@Param("userId") Integer userId);

    @Select("""
            SELECT m.id AS movieId, m.title,
                   m.poster_image_url AS posterImageUrl,
                   COALESCE(NULLIF(ma.role, ''), ma.type) AS role,
                   LEFT(m.release_premiere, 4) AS year
            FROM `MovieAndActor` ma
            JOIN `Movie` m ON m.id = ma.movie_id
            WHERE ma.actor_id = #{actorId}
            ORDER BY m.release_premiere DESC, m.id DESC
            """)
    List<FilmEntry> findFilmsByActorId(@Param("actorId") Integer actorId);
}
