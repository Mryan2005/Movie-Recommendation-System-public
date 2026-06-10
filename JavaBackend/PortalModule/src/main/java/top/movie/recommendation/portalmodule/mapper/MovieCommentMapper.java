package top.movie.recommendation.portalmodule.mapper;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import top.movie.recommendation.portalmodule.model.MovieComment;

import java.util.List;

@Mapper
public interface MovieCommentMapper {

    @Insert("""
            INSERT INTO `movie_comment` (user_id, movie_id, rating, content, created_at)
            VALUES (#{userId}, #{movieId}, #{rating}, #{content}, NOW(3))
            """)
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(MovieComment comment);

    @Select("""
            <script>
            SELECT
                mc.id,
                mc.user_id AS userId,
                mc.movie_id AS movieId,
                mc.rating,
                mc.content,
                mc.created_at AS createdAt,
                u.username,
                u.nickname,
                COALESCE(lc.cnt, 0) AS likesCount,
                IF(cul.user_id IS NOT NULL, TRUE, FALSE) AS likedByCurrentUser
            FROM `movie_comment` mc
            JOIN `user` u ON u.id = mc.user_id
            LEFT JOIN (
                SELECT comment_id, COUNT(*) AS cnt
                FROM `movie_comment_like`
                GROUP BY comment_id
            ) lc ON lc.comment_id = mc.id
            LEFT JOIN `movie_comment_like` cul ON cul.comment_id = mc.id AND cul.user_id = #{currentUserId}
            WHERE mc.movie_id = #{movieId}
            <if test="sort == 'hottest'">
            ORDER BY likesCount DESC, mc.created_at DESC
            </if>
            <if test="sort != 'hottest'">
            ORDER BY mc.created_at DESC
            </if>
            </script>
            """)
    List<MovieComment> findByMovieId(@Param("movieId") Integer movieId,
                                     @Param("sort") String sort,
                                     @Param("currentUserId") Integer currentUserId);

    @Insert("""
            INSERT IGNORE INTO `movie_comment_like` (user_id, comment_id, created_at)
            VALUES (#{userId}, #{commentId}, NOW(3))
            """)
    int insertLike(@Param("userId") Integer userId, @Param("commentId") Integer commentId);

    @Delete("""
            DELETE FROM `movie_comment_like`
            WHERE user_id = #{userId} AND comment_id = #{commentId}
            """)
    int deleteLike(@Param("userId") Integer userId, @Param("commentId") Integer commentId);

    @Select("""
            SELECT COUNT(*) > 0
            FROM `movie_comment_like`
            WHERE user_id = #{userId} AND comment_id = #{commentId}
            """)
    boolean existsLike(@Param("userId") Integer userId, @Param("commentId") Integer commentId);
}
