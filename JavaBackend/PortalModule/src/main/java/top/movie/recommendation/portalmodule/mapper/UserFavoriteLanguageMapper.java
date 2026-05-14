package top.movie.recommendation.portalmodule.mapper;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import top.movie.recommendation.portalmodule.model.UserFavoriteLanguage;

import java.util.List;

@Mapper
public interface UserFavoriteLanguageMapper {

    @Select("SELECT * FROM `UserFavoriteLanguage` WHERE user_id = #{userId} ORDER BY id DESC")
    List<UserFavoriteLanguage> findByUserId(@Param("userId") Integer userId);

    @Delete("DELETE FROM `UserFavoriteLanguage` WHERE user_id = #{userId}")
    int deleteByUserId(@Param("userId") Integer userId);

    @Insert("""
            <script>
            INSERT INTO `UserFavoriteLanguage` (user_id, name, image_url)
            VALUES
            <foreach collection="items" item="item" separator=",">
                (#{userId}, #{item.name}, #{item.imageUrl})
            </foreach>
            </script>
            """)
    int insertBatch(@Param("userId") Integer userId, @Param("items") List<UserFavoriteLanguage> items);
}
