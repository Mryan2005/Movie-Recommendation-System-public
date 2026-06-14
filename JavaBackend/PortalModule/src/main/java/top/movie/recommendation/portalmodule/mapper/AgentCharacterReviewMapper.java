package top.movie.recommendation.portalmodule.mapper;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import top.movie.recommendation.portalmodule.model.AgentCharacterReview;

import java.util.List;

@Mapper
public interface AgentCharacterReviewMapper {

    @Insert("""
            INSERT INTO `agent_character_review` (agent_id, character_id, content, created_at)
            VALUES (#{agentId}, #{characterId}, #{content}, NOW(3))
            """)
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(AgentCharacterReview review);

    @Select("""
            SELECT
                id,
                agent_id AS agentId,
                character_id AS characterId,
                content,
                created_at AS createdAt
            FROM `agent_character_review`
            WHERE agent_id = #{agentId}
              AND character_id = #{characterId}
            LIMIT 1
            """)
    AgentCharacterReview findByAgentAndCharacter(@Param("agentId") Integer agentId, @Param("characterId") Integer characterId);

    @Select("""
            SELECT
                id,
                agent_id AS agentId,
                character_id AS characterId,
                content,
                created_at AS createdAt
            FROM `agent_character_review`
            WHERE agent_id = #{agentId}
            ORDER BY created_at DESC
            """)
    List<AgentCharacterReview> findByAgentId(@Param("agentId") Integer agentId);

    @Delete("""
            DELETE FROM `agent_character_review`
            WHERE agent_id = #{agentId}
            """)
    int deleteByAgentId(@Param("agentId") Integer agentId);
}
