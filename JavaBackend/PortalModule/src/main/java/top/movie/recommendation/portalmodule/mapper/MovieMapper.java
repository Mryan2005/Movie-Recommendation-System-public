package top.movie.recommendation.portalmodule.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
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
                          @Param("language") String language,
                          @Param("mainType") String mainType,
                          @Param("releaseYear") String releaseYear);

    @Select("""
            SELECT *
            FROM `Movie`
            WHERE main_type LIKE '%电影%'
              AND release_premiere IS NOT NULL
              AND release_premiere != ''
              AND COALESCE(
                    STR_TO_DATE(release_premiere, '%Y-%m-%d'),
                    STR_TO_DATE(release_premiere, '%Y/%m/%d'),
                    STR_TO_DATE(release_premiere, '%Y.%m.%d')
                  ) IS NOT NULL
              AND YEAR(
                    COALESCE(
                      STR_TO_DATE(release_premiere, '%Y-%m-%d'),
                      STR_TO_DATE(release_premiere, '%Y/%m/%d'),
                      STR_TO_DATE(release_premiere, '%Y.%m.%d')
                    )
                  ) = YEAR(CURDATE())
              AND COALESCE(
                    STR_TO_DATE(release_premiere, '%Y-%m-%d'),
                    STR_TO_DATE(release_premiere, '%Y/%m/%d'),
                    STR_TO_DATE(release_premiere, '%Y.%m.%d')
                  ) <= CURDATE()
            ORDER BY COALESCE(
                      STR_TO_DATE(release_premiere, '%Y-%m-%d'),
                      STR_TO_DATE(release_premiere, '%Y/%m/%d'),
                      STR_TO_DATE(release_premiere, '%Y.%m.%d')
                    ) DESC,
                     id DESC
            LIMIT #{limit}
            """)
    List<Movie> findLatestReleased(@Param("limit") int limit);
}
