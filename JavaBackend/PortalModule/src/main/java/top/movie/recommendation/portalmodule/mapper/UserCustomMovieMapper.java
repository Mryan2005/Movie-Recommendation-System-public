package top.movie.recommendation.portalmodule.mapper;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import top.movie.recommendation.portalmodule.model.UserCustomMovie;

import java.util.List;

@Mapper
public interface UserCustomMovieMapper {

    @Select("SELECT * FROM `UserCustomMovie` WHERE user_id = #{userId} ORDER BY id DESC")
    List<UserCustomMovie> findByUserId(@Param("userId") Integer userId);

    @Delete("DELETE FROM `UserCustomMovie` WHERE user_id = #{userId}")
    int deleteByUserId(@Param("userId") Integer userId);

    @Insert("""
            <script>
            INSERT INTO `UserCustomMovie` (user_id, title, genre, language, type, director, summary, year, image_url)
            VALUES
            <foreach collection="items" item="item" separator=",">
                (#{userId}, #{item.title}, #{item.genre}, #{item.language}, #{item.type}, #{item.director}, #{item.summary}, #{item.year}, #{item.imageUrl})
            </foreach>
            </script>
            """)
    int insertBatch(@Param("userId") Integer userId, @Param("items") List<UserCustomMovie> items);
}
