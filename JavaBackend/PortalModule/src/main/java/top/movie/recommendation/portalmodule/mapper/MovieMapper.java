package top.movie.recommendation.portalmodule.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import top.movie.recommendation.portalmodule.model.CastMember;
import top.movie.recommendation.portalmodule.model.Movie;

import java.util.List;

@Mapper
public interface MovieMapper {

    @Select("SELECT * FROM `Movie` WHERE id = #{id}")
    Movie findById(@Param("id") Integer id);

    @Select("SELECT * FROM `Movie` ORDER BY id DESC LIMIT #{limit} OFFSET #{offset}")
    List<Movie> findPage(@Param("offset") int offset, @Param("limit") int limit);

    @Select("SELECT COUNT(*) FROM `Movie`")
    long countAll();

    @Select("""
            <script>
            SELECT id FROM `Movie`
            WHERE id IN
            <foreach collection="ids" item="id" open="(" separator="," close=")">
                #{id}
            </foreach>
            </script>
            """)
    List<Integer> findExistingIds(@Param("ids") List<Integer> ids);

    @Select("""
            <script>
            SELECT * FROM `Movie`
            WHERE id IN
            <foreach collection="ids" item="id" open="(" separator="," close=")">
                #{id}
            </foreach>
            </script>
            """)
    List<Movie> findByIds(@Param("ids") List<Integer> ids);

    @Select("""
            SELECT m.* FROM `UserFavoriteMovie` ufm
            JOIN `Movie` m ON m.id = ufm.movie_id
            WHERE ufm.user_id = #{userId}
            ORDER BY ufm.movie_id DESC
            """)
    List<Movie> findFavoritesByUserId(@Param("userId") Integer userId);

    @Select("SELECT * FROM `Movie` WHERE title LIKE CONCAT('%', #{keyword}, '%') ORDER BY id DESC LIMIT #{limit} OFFSET #{offset}")
    List<Movie> searchByTitle(@Param("keyword") String keyword, @Param("offset") int offset, @Param("limit") int limit);

    @Select("SELECT COUNT(*) FROM `Movie` WHERE title LIKE CONCAT('%', #{keyword}, '%')")
    long countByKeyword(@Param("keyword") String keyword);

    @Select("""
            <script>
            SELECT * FROM `Movie`
            <where>
                <if test="keyword != null and keyword != ''">
                    AND title LIKE CONCAT('%', #{keyword}, '%')
                </if>
                <if test="genre != null and genre != ''">
                    AND genre LIKE CONCAT('%', #{genre}, '%')
                </if>
                <if test="genreExclude != null and genreExclude != ''">
                    AND genre NOT LIKE CONCAT('%', #{genreExclude}, '%')
                </if>
                <if test="language != null and language != ''">
                    AND language LIKE CONCAT('%', #{language}, '%')
                </if>
                <if test="mainType != null and mainType != ''">
                    AND main_type LIKE CONCAT('%', #{mainType}, '%')
                </if>
                <if test="releaseYear != null and releaseYear != ''">
                    AND release_premiere LIKE CONCAT(#{releaseYear}, '%')
                </if>
            </where>
            ORDER BY release_premiere DESC, id DESC
            LIMIT #{limit} OFFSET #{offset}
            </script>
            """)
    List<Movie> searchWithFilters(@Param("keyword") String keyword,
                                  @Param("genre") String genre,
                                  @Param("genreExclude") String genreExclude,
                                  @Param("language") String language,
                                  @Param("mainType") String mainType,
                                  @Param("releaseYear") String releaseYear,
                                  @Param("offset") int offset,
                                  @Param("limit") int limit);

    @Select("""
            <script>
            SELECT COUNT(*) FROM `Movie`
            <where>
                <if test="keyword != null and keyword != ''">
                    AND title LIKE CONCAT('%', #{keyword}, '%')
                </if>
                <if test="genre != null and genre != ''">
                    AND genre LIKE CONCAT('%', #{genre}, '%')
                </if>
                <if test="genreExclude != null and genreExclude != ''">
                    AND genre NOT LIKE CONCAT('%', #{genreExclude}, '%')
                </if>
                <if test="language != null and language != ''">
                    AND language LIKE CONCAT('%', #{language}, '%')
                </if>
                <if test="mainType != null and mainType != ''">
                    AND main_type LIKE CONCAT('%', #{mainType}, '%')
                </if>
                <if test="releaseYear != null and releaseYear != ''">
                    AND release_premiere LIKE CONCAT(#{releaseYear}, '%')
                </if>
            </where>
            </script>
            """)
    long countWithFilters(@Param("keyword") String keyword,
                          @Param("genre") String genre,
                          @Param("genreExclude") String genreExclude,
                          @Param("language") String language,
                          @Param("mainType") String mainType,
                          @Param("releaseYear") String releaseYear);

    @Select("""
            SELECT *
            FROM (
              SELECT
                m.*,
                COALESCE(
                  STR_TO_DATE(m.release_premiere, '%Y-%m-%d'),
                  STR_TO_DATE(m.release_premiere, '%Y/%m/%d'),
                  STR_TO_DATE(m.release_premiere, '%Y.%m.%d')
                ) AS release_date
              FROM `Movie` m
              WHERE m.main_type LIKE '%电影%'
                AND m.release_premiere IS NOT NULL
                AND m.release_premiere != ''
            ) t
            WHERE t.release_date IS NOT NULL
              AND YEAR(t.release_date) = YEAR(CURDATE())
              AND t.release_date <= CURDATE()
            ORDER BY t.release_date DESC, t.id DESC
            LIMIT #{limit}
            """)
    List<Movie> findLatestReleased(@Param("limit") int limit);

    @Select("""
            SELECT a.id AS actorId, a.name, ma.role, a.image_url AS imageUrl
            FROM `MovieAndActor` ma
            JOIN `Actor` a ON a.id = ma.actor_id
            WHERE ma.movie_id = #{movieId}
            ORDER BY a.id
            """)
    List<CastMember> findCastByMovieId(@Param("movieId") Integer movieId);
}
