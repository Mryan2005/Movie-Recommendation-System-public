package top.movie.recommendation.portalmodule.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import top.movie.recommendation.portalmodule.model.Agent;

import java.util.Optional;

@Mapper
public interface AgentMapper {

    @Select("SELECT id, username, password_hash AS passwordHash, nickname, age, gender, occupation, interests_json AS interestsJson, token, is_active AS isActive, created_at AS createdAt, updated_at AS updatedAt FROM agent WHERE id = #{id} AND is_active = true")
    Optional<Agent> findActiveById(@Param("id") Integer id);

    @Update("UPDATE agent SET token = #{token}, updated_at = NOW(3) WHERE id = #{id}")
    int updateToken(@Param("id") Integer id, @Param("token") String token);
}
