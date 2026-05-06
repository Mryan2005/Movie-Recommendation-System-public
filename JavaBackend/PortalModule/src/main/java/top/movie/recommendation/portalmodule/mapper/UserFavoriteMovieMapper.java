package top.movie.recommendation.portalmodule.mapper;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface UserFavoriteMovieMapper {

    @Delete("DELETE FROM `UserFavoriteMovie` WHERE user_id = #{userId}")
    int deleteByUserId(@Param("userId") Integer userId);

    @Insert("""
            <script>
            INSERT INTO `UserFavoriteMovie` (user_id, movie_id)
            VALUES
            <foreach collection="movieIds" item="movieId" separator=",">
                (#{userId}, #{movieId})
            </foreach>
            </script>
            """)
    int insertBatch(@Param("userId") Integer userId, @Param("movieIds") List<Integer> movieIds);
}
