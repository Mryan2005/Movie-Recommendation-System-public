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
                mc.is_blocked AS isBlocked,
                mc.created_at AS createdAt,
                u.username,
                u.nickname,
                COALESCE(lc.cnt, 0) AS likesCount,
                IF(cul.user_id IS NOT NULL, TRUE, FALSE) AS likedByCurrentUser,
                ect.emotion_category AS emotionTag,
                ect.sentiment AS sentiment
            FROM `movie_comment` mc
            JOIN `User` u ON u.id = mc.user_id
            LEFT JOIN (
                SELECT comment_id, COUNT(*) AS cnt
                FROM `MovieCommentLike`
                GROUP BY comment_id
            ) lc ON lc.comment_id = mc.id
            LEFT JOIN `MovieCommentLike` cul ON cul.comment_id = mc.id AND cul.user_id = #{currentUserId}
            LEFT JOIN `CommentEmotionTag` ect ON ect.comment_id = mc.id
                AND ect.comment_type = 'movie'
                AND ect.id = (
                    SELECT MAX(id) FROM `CommentEmotionTag`
                    WHERE comment_id = mc.id AND comment_type = 'movie'
                )
            WHERE mc.movie_id = #{movieId}
            AND mc.is_blocked = FALSE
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
            INSERT IGNORE INTO `MovieCommentLike` (user_id, comment_id, created_at)
            VALUES (#{userId}, #{commentId}, NOW(3))
            """)
    int insertLike(@Param("userId") Integer userId, @Param("commentId") Integer commentId);

    @Delete("""
            DELETE FROM `MovieCommentLike`
            WHERE user_id = #{userId} AND comment_id = #{commentId}
            """)
    int deleteLike(@Param("userId") Integer userId, @Param("commentId") Integer commentId);

    @Select("""
            SELECT COUNT(*) > 0
            FROM `MovieCommentLike`
            WHERE user_id = #{userId} AND comment_id = #{commentId}
            """)
    boolean existsLike(@Param("userId") Integer userId, @Param("commentId") Integer commentId);

    @Select("SELECT id, user_id AS userId, movie_id AS movieId, rating, content, created_at AS createdAt FROM `movie_comment` WHERE id = #{id}")
    MovieComment findById(@Param("id") Integer id);

    @Delete("DELETE FROM `movie_comment` WHERE id = #{id}")
    int deleteById(@Param("id") Integer id);

    @Select("""
            SELECT
                mc.id, mc.user_id AS userId, mc.movie_id AS movieId,
                mc.rating, mc.content, mc.is_blocked AS isBlocked, mc.created_at AS createdAt,
                m.title AS movieTitle,
                COALESCE(lc.cnt, 0) AS likesCount,
                ect.emotion_category AS emotionTag,
                ect.sentiment AS sentiment
            FROM `movie_comment` mc
            JOIN `Movie` m ON m.id = mc.movie_id
            LEFT JOIN (
                SELECT comment_id, COUNT(*) AS cnt FROM `MovieCommentLike` GROUP BY comment_id
            ) lc ON lc.comment_id = mc.id
            LEFT JOIN `CommentEmotionTag` ect ON ect.comment_id = mc.id
                AND ect.comment_type = 'movie'
                AND ect.id = (
                    SELECT MAX(id) FROM `CommentEmotionTag`
                    WHERE comment_id = mc.id AND comment_type = 'movie'
                )
            WHERE mc.user_id = #{userId}
            AND mc.is_blocked = FALSE
            ORDER BY mc.created_at DESC
            """)
    List<MovieComment> findByUserId(@Param("userId") Integer userId);
}
