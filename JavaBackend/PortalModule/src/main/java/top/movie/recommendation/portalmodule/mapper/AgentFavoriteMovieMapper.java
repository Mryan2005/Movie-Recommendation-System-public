package top.movie.recommendation.portalmodule.mapper;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import top.movie.recommendation.portalmodule.model.AgentFavoriteMovie;

import java.util.List;

@Mapper
public interface AgentFavoriteMovieMapper {

    @Insert("""
            INSERT IGNORE INTO `UserFavoriteMovie` (user_id, movie_id)
            VALUES (#{agentId}, #{movieId})
            """)
    int insert(AgentFavoriteMovie favorite);

    @Select("""
            SELECT
                user_id AS agentId,
                movie_id AS movieId
            FROM `UserFavoriteMovie`
            WHERE user_id = #{agentId}
            ORDER BY movie_id DESC
            """)
    List<AgentFavoriteMovie> findByAgentId(@Param("agentId") Integer agentId);

    @Delete("""
            DELETE FROM `UserFavoriteMovie`
            WHERE user_id = #{agentId}
              AND movie_id = #{movieId}
            """)
    int deleteByAgentAndMovie(@Param("agentId") Integer agentId, @Param("movieId") Integer movieId);

    @Delete("""
            DELETE FROM `UserFavoriteMovie`
            WHERE user_id = #{agentId}
            """)
    int deleteByAgentId(@Param("agentId") Integer agentId);
}
