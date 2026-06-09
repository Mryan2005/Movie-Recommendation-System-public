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
            INSERT IGNORE INTO `agent_favorite_movie` (agent_id, movie_id, created_at)
            VALUES (#{agentId}, #{movieId}, NOW(3))
            """)
    int insert(AgentFavoriteMovie favorite);

    @Select("""
            SELECT
                agent_id AS agentId,
                movie_id AS movieId,
                created_at AS createdAt
            FROM `agent_favorite_movie`
            WHERE agent_id = #{agentId}
            ORDER BY created_at DESC
            """)
    List<AgentFavoriteMovie> findByAgentId(@Param("agentId") Integer agentId);

    @Delete("""
            DELETE FROM `agent_favorite_movie`
            WHERE agent_id = #{agentId}
              AND movie_id = #{movieId}
            """)
    int deleteByAgentAndMovie(@Param("agentId") Integer agentId, @Param("movieId") Integer movieId);
}
