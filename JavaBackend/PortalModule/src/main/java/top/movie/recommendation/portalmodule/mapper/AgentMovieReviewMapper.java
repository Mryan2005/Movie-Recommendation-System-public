package top.movie.recommendation.portalmodule.mapper;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import top.movie.recommendation.portalmodule.model.AgentMovieReview;

import java.util.List;

@Mapper
public interface AgentMovieReviewMapper {

    @Insert("""
            INSERT INTO `agent_movie_review` (agent_id, movie_id, content, created_at)
            VALUES (#{agentId}, #{movieId}, #{content}, NOW(3))
            """)
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(AgentMovieReview review);

    @Select("""
            SELECT
                id,
                agent_id AS agentId,
                movie_id AS movieId,
                content,
                created_at AS createdAt
            FROM `agent_movie_review`
            WHERE agent_id = #{agentId}
              AND movie_id = #{movieId}
            LIMIT 1
            """)
    AgentMovieReview findByAgentAndMovie(@Param("agentId") Integer agentId, @Param("movieId") Integer movieId);

    @Select("""
            SELECT
                id,
                agent_id AS agentId,
                movie_id AS movieId,
                content,
                created_at AS createdAt
            FROM `agent_movie_review`
            WHERE agent_id = #{agentId}
            ORDER BY created_at DESC
            """)
    List<AgentMovieReview> findByAgentId(@Param("agentId") Integer agentId);
}
