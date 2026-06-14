package top.movie.recommendation.portalmodule.mapper;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import top.movie.recommendation.portalmodule.model.AgentActorReview;

import java.util.List;

@Mapper
public interface AgentActorReviewMapper {

    @Insert("""
            INSERT INTO `agent_actor_review` (agent_id, actor_id, content, created_at)
            VALUES (#{agentId}, #{actorId}, #{content}, NOW(3))
            """)
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(AgentActorReview review);

    @Select("""
            SELECT
                id,
                agent_id AS agentId,
                actor_id AS actorId,
                content,
                created_at AS createdAt
            FROM `agent_actor_review`
            WHERE agent_id = #{agentId}
              AND actor_id = #{actorId}
            LIMIT 1
            """)
    AgentActorReview findByAgentAndActor(@Param("agentId") Integer agentId, @Param("actorId") Integer actorId);

    @Select("""
            SELECT
                id,
                agent_id AS agentId,
                actor_id AS actorId,
                content,
                created_at AS createdAt
            FROM `agent_actor_review`
            WHERE agent_id = #{agentId}
            ORDER BY created_at DESC
            """)
    List<AgentActorReview> findByAgentId(@Param("agentId") Integer agentId);

    @Delete("""
            DELETE FROM `agent_actor_review`
            WHERE agent_id = #{agentId}
            """)
    int deleteByAgentId(@Param("agentId") Integer agentId);
}
