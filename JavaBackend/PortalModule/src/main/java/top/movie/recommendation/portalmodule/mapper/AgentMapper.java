package top.movie.recommendation.portalmodule.mapper;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import top.movie.recommendation.portalmodule.model.Agent;

@Mapper
public interface AgentMapper {

    @Select("""
            SELECT
                id,
                username,
                password_hash AS passwordHash,
                nickname,
                age,
                gender,
                occupation,
                interests_json AS interestsJson,
                token,
                is_active AS isActive,
                created_at AS createdAt,
                updated_at AS updatedAt
            FROM `agent`
            WHERE id = #{id}
              AND is_active = true
            LIMIT 1
            """)
    Agent findById(@Param("id") Integer id);

    @Select("""
            SELECT
                id,
                username,
                password_hash AS passwordHash,
                nickname,
                age,
                gender,
                occupation,
                interests_json AS interestsJson,
                token,
                is_active AS isActive,
                created_at AS createdAt,
                updated_at AS updatedAt
            FROM `agent`
            WHERE username = #{username}
              AND is_active = true
            LIMIT 1
            """)
    Agent findByUsername(@Param("username") String username);

    @Select("SELECT COUNT(*) FROM `agent` WHERE username = #{username}")
    int countByUsername(@Param("username") String username);

    @Insert("""
            INSERT INTO `agent` (
                username,
                password_hash,
                nickname,
                age,
                gender,
                occupation,
                interests_json,
                is_active,
                created_at,
                updated_at
            ) VALUES (
                #{username},
                #{passwordHash},
                #{nickname},
                #{age},
                #{gender},
                #{occupation},
                #{interestsJson},
                true,
                NOW(3),
                NOW(3)
            )
            """)
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(Agent agent);

    @Update("""
            UPDATE `agent`
            SET token = #{token},
                updated_at = NOW(3)
            WHERE id = #{id}
            """)
    int updateToken(@Param("id") Integer id, @Param("token") String token);
}
