package top.movie.recommendation.portalmodule.mapper;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import top.movie.recommendation.portalmodule.model.Agent;

import java.util.Optional;

@Mapper
public interface AgentMapper {

    @Insert("INSERT INTO agent (username, password_hash, nickname, age, gender, occupation, " +
            "interests_json, token, is_active, created_at, updated_at) " +
            "VALUES (#{username}, #{passwordHash}, #{nickname}, #{age}, #{gender}, #{occupation}, " +
            "#{interestsJson}, #{token}, true, NOW(3), NOW(3))")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(Agent agent);

    @Select("SELECT id, username, password_hash AS passwordHash, nickname, age, gender, " +
            "occupation, interests_json AS interestsJson, token, " +
            "is_active AS isActive, created_at AS createdAt, updated_at AS updatedAt " +
            "FROM agent WHERE username = #{username}")
    Optional<Agent> findByUsername(@Param("username") String username);

    @Select("SELECT id, username, password_hash AS passwordHash, nickname, age, gender, " +
            "occupation, interests_json AS interestsJson, token, " +
            "is_active AS isActive, created_at AS createdAt, updated_at AS updatedAt " +
            "FROM agent WHERE id = #{id} AND is_active = true")
    Optional<Agent> findActiveById(@Param("id") Integer id);

    @Update("UPDATE agent SET token = #{token}, updated_at = NOW(3) WHERE id = #{id}")
    int updateToken(@Param("id") Integer id, @Param("token") String token);

    @Update("UPDATE agent SET password_hash = #{passwordHash}, updated_at = NOW(3) WHERE id = #{id}")
    int updatePasswordHash(@Param("id") Integer id, @Param("passwordHash") String passwordHash);
    @Select("SELECT id, username, password_hash AS passwordHash, nickname, age, gender, occupation, interests_json AS interestsJson, token, is_active AS isActive, created_at AS createdAt, updated_at AS updatedAt FROM agent WHERE id = #{id} AND is_active = true")
    Optional<Agent> findActiveById(@Param("id") Integer id);

    @Select("SELECT id, username, password_hash AS passwordHash, nickname, age, gender, occupation, interests_json AS interestsJson, token, is_active AS isActive, created_at AS createdAt, updated_at AS updatedAt FROM agent WHERE username = #{username}")
    Optional<Agent> findByUsername(@Param("username") String username);

    @Select("SELECT COUNT(*) FROM agent WHERE username = #{username}")
    int countByUsername(@Param("username") String username);

    @Delete("DELETE FROM agent WHERE id = #{id}")
    int deleteById(@Param("id") Integer id);
    @Insert("INSERT INTO agent (username, password_hash, nickname, age, gender, occupation, interests_json, is_active, created_at, updated_at) VALUES (#{username}, #{passwordHash}, #{nickname}, #{age}, #{gender}, #{occupation}, #{interestsJson}, true, NOW(3), NOW(3))")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(Agent agent);

    @Update("UPDATE agent SET token = #{token}, updated_at = NOW(3) WHERE id = #{id}")
    int updateToken(@Param("id") Integer id, @Param("token") String token);
}
