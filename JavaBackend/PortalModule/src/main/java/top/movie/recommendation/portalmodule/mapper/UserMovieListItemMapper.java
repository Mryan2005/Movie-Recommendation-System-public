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

    @Select("""
            SELECT i.*
            FROM `UserMovieListItem` i
            JOIN `UserMovieList` l ON l.id = i.list_id
            WHERE l.user_id = #{userId}
            ORDER BY i.updatedAt DESC, i.id DESC
            """)
    List<UserMovieListItem> findByUserId(@Param("userId") Integer userId);

    @Select("SELECT COUNT(*) FROM `UserMovieListItem` WHERE list_id = #{listId} AND movie_id = #{movieId}")
    int countByListAndMovie(@Param("listId") Integer listId, @Param("movieId") Integer movieId);

    @Insert("""
            INSERT INTO `UserMovieListItem` (list_id, movie_id, note)
            VALUES (#{listId}, #{movieId}, #{note})
            """)
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(UserMovieListItem item);

    @Update("""
            UPDATE `UserMovieListItem`
            SET note = #{note},
                updatedAt = NOW(3)
            WHERE id = #{id}
              AND list_id IN (
                SELECT id FROM `UserMovieList` WHERE user_id = #{userId}
              )
            """)
    int updateNote(@Param("id") Integer id, @Param("userId") Integer userId, @Param("note") String note);

    @Delete("""
            DELETE FROM `UserMovieListItem`
            WHERE id = #{id}
              AND list_id IN (
                SELECT id FROM `UserMovieList` WHERE user_id = #{userId}
              )
            """)
    int deleteById(@Param("id") Integer id, @Param("userId") Integer userId);

    @Delete("DELETE FROM `UserMovieListItem` WHERE list_id = #{listId}")
    int deleteByListId(@Param("listId") Integer listId);
}
