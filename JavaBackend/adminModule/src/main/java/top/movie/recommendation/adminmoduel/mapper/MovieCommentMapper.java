package top.movie.recommendation.adminmoduel.mapper;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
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
                mc.is_blocked AS isBlocked,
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

    @Update("UPDATE `movie_comment` SET is_blocked = #{blocked} WHERE id = #{id}")
    int updateBlocked(@Param("id") Integer id, @Param("blocked") Boolean blocked);

    @Delete("<script>DELETE FROM `movie_comment` WHERE id IN <foreach item='id' collection='ids' open='(' separator=',' close=')'>#{id}</foreach></script>")
    int deleteByIds(@Param("ids") List<Integer> ids);

    @Select("<script>" +
            "SELECT mc.id, mc.user_id AS userId, mc.movie_id AS movieId, mc.rating, mc.content, mc.is_blocked AS isBlocked, mc.created_at AS createdAt, " +
            "u.username, u.nickname, m.title AS movieTitle, COALESCE(lc.cnt, 0) AS likesCount " +
            "FROM movie_comment mc " +
            "JOIN User u ON u.id = mc.user_id " +
            "JOIN Movie m ON m.id = mc.movie_id " +
            "LEFT JOIN (SELECT comment_id, COUNT(*) AS cnt FROM MovieCommentLike GROUP BY comment_id) lc ON lc.comment_id = mc.id " +
            "<where>" +
            "<if test='keyword != null and keyword != \"\"'>" +
            "AND (u.username LIKE CONCAT('%', #{keyword}, '%') OR u.nickname LIKE CONCAT('%', #{keyword}, '%') OR m.title LIKE CONCAT('%', #{keyword}, '%') OR mc.content LIKE CONCAT('%', #{keyword}, '%'))" +
            "</if>" +
            "<if test='ratingMin != null'>AND mc.rating &gt;= #{ratingMin}</if>" +
            "<if test='ratingMax != null'>AND mc.rating &lt;= #{ratingMax}</if>" +
            "</where>" +
            "ORDER BY mc.created_at DESC LIMIT #{offset}, #{size}" +
            "</script>")
    List<MovieComment> searchPage(@Param("keyword") String keyword,
                                  @Param("ratingMin") Integer ratingMin,
                                  @Param("ratingMax") Integer ratingMax,
                                  @Param("offset") int offset,
                                  @Param("size") int size);

    @Select("<script>" +
            "SELECT COUNT(*) FROM movie_comment mc " +
            "JOIN User u ON u.id = mc.user_id " +
            "JOIN Movie m ON m.id = mc.movie_id " +
            "<where>" +
            "<if test='keyword != null and keyword != \"\"'>" +
            "AND (u.username LIKE CONCAT('%', #{keyword}, '%') OR u.nickname LIKE CONCAT('%', #{keyword}, '%') OR m.title LIKE CONCAT('%', #{keyword}, '%') OR mc.content LIKE CONCAT('%', #{keyword}, '%'))" +
            "</if>" +
            "<if test='ratingMin != null'>AND mc.rating &gt;= #{ratingMin}</if>" +
            "<if test='ratingMax != null'>AND mc.rating &lt;= #{ratingMax}</if>" +
            "</where>" +
            "</script>")
    int countSearch(@Param("keyword") String keyword,
                    @Param("ratingMin") Integer ratingMin,
                    @Param("ratingMax") Integer ratingMax);
}
