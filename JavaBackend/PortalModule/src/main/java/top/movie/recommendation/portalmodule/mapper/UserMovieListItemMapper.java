package top.movie.recommendation.portalmodule.mapper;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import top.movie.recommendation.portalmodule.model.UserMovieListItem;

import java.util.List;

@Mapper
public interface UserMovieListItemMapper {

    @Select("SELECT * FROM `UserMovieListItem` WHERE user_id = #{userId} ORDER BY updatedAt DESC, id DESC")
    List<UserMovieListItem> findByUserId(@Param("userId") Integer userId);

    @Select("SELECT COUNT(*) FROM `UserMovieListItem` WHERE user_id = #{userId} AND movie_id = #{movieId}")
    int countByUserAndMovie(@Param("userId") Integer userId, @Param("movieId") Integer movieId);

    @Insert("""
            INSERT INTO `UserMovieListItem` (user_id, movie_id, note, createdAt, updatedAt)
            VALUES (#{userId}, #{movieId}, #{note}, NOW(3), NOW(3))
            """)
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(UserMovieListItem item);

    @Update("""
            UPDATE `UserMovieListItem`
            SET note = #{note},
                updatedAt = NOW(3)
            WHERE id = #{id}
              AND user_id = #{userId}
            """)
    int updateNote(@Param("id") Integer id, @Param("userId") Integer userId, @Param("note") String note);

    @Delete("DELETE FROM `UserMovieListItem` WHERE id = #{id} AND user_id = #{userId}")
    int deleteById(@Param("id") Integer id, @Param("userId") Integer userId);
}
