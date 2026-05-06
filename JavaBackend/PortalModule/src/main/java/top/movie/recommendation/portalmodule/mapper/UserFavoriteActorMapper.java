package top.movie.recommendation.portalmodule.mapper;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface UserFavoriteActorMapper {

    @Delete("DELETE FROM `UserFavoriteActor` WHERE user_id = #{userId}")
    int deleteByUserId(@Param("userId") Integer userId);

    @Insert("""
            <script>
            INSERT INTO `UserFavoriteActor` (user_id, actor_id)
            VALUES
            <foreach collection="actorIds" item="actorId" separator=",">
                (#{userId}, #{actorId})
            </foreach>
            </script>
            """)
    int insertBatch(@Param("userId") Integer userId, @Param("actorIds") List<Integer> actorIds);
}
