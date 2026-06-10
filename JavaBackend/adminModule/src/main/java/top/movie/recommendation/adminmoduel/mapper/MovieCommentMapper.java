package top.movie.recommendation.adminmoduel.mapper;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import top.movie.recommendation.adminmoduel.entity.MovieComment;

import java.util.List;

@Mapper
public interface MovieCommentMapper {

    @Select("""
            SELECT
                mc.id,
                mc.user_id AS userId,
                mc.movie_id AS movieId,
                mc.rating,
                mc.content,
                mc.created_at AS createdAt,
                u.username,
                u.nickname,
                m.title AS movieTitle,
                COALESCE(lc.cnt, 0) AS likesCount
            FROM `movie_comment` mc
            JOIN `User` u ON u.id = mc.user_id
            JOIN `Movie` m ON m.id = mc.movie_id
            LEFT JOIN (
                SELECT comment_id, COUNT(*) AS cnt
                FROM `MovieCommentLike`
                GROUP BY comment_id
            ) lc ON lc.comment_id = mc.id
            ORDER BY mc.created_at DESC
            LIMIT #{offset}, #{size}
            """)
    List<MovieComment> findPage(@Param("offset") int offset, @Param("size") int size);

    @Select("SELECT COUNT(*) FROM `movie_comment`")
    int countAll();

    @Delete("DELETE FROM `movie_comment` WHERE id = #{id}")
    int deleteById(@Param("id") Integer id);

    @Delete("<script>DELETE FROM `movie_comment` WHERE id IN <foreach item='id' collection='ids' open='(' separator=',' close=')'>#{id}</foreach></script>")
    int deleteByIds(@Param("ids") List<Integer> ids);
}
