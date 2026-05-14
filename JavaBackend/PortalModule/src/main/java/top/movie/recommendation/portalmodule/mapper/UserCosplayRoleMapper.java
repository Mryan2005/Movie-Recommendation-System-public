package top.movie.recommendation.portalmodule.mapper;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import top.movie.recommendation.portalmodule.model.UserCosplayRole;

import java.util.List;

@Mapper
public interface UserCosplayRoleMapper {

    @Select("SELECT * FROM `UserCosplayRole` WHERE user_id = #{userId} ORDER BY id DESC")
    List<UserCosplayRole> findByUserId(@Param("userId") Integer userId);

    @Delete("DELETE FROM `UserCosplayRole` WHERE user_id = #{userId}")
    int deleteByUserId(@Param("userId") Integer userId);

    @Insert("""
            <script>
            INSERT INTO `UserCosplayRole` (user_id, name, source, image_url)
            VALUES
            <foreach collection="items" item="item" separator=",">
                (#{userId}, #{item.name}, #{item.source}, #{item.imageUrl})
            </foreach>
            </script>
            """)
    int insertBatch(@Param("userId") Integer userId, @Param("items") List<UserCosplayRole> items);
}
