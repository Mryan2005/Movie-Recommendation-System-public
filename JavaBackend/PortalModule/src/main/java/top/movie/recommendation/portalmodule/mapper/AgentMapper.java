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
                favorite_genres AS favoriteGenres,
                disliked_genres AS dislikedGenres,
                email,
                token,
                is_active AS isActive,
                createdAt,              
                updatedAt               
            FROM `User`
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
                favorite_genres AS favoriteGenres,
                disliked_genres AS dislikedGenres,
                email,
                token,
                is_active AS isActive,
                createdAt,              
                updatedAt               
            FROM `User`
            WHERE username = #{username}
              AND is_active = true
            LIMIT 1
            """)
    Agent findByUsername(@Param("username") String username);

    @Select("SELECT COUNT(*) FROM `User` WHERE username = #{username}")
    int countByUsername(@Param("username") String username);

    @Insert("""
            INSERT INTO `User` (
                username,
                password,
                password_hash,
                email,
                nickname,
                age,
                sex,
                gender,
                occupation,
                interests_json,
                is_active,
                self_introduction,
                personal_signature,
                isDeleted,
                createdAt,
                updatedAt               
            ) VALUES (
                #{username},
                #{passwordHash},
                #{passwordHash},
                CONCAT(#{username}, '@agent.sim'),
                #{nickname},
                #{age},
                #{gender},
                #{gender},
                #{occupation},
                #{interestsJson},
                true,
                '影视社区仿真代理',
                '仿真用户测试中...',
                false,
                NOW(3),
                NOW(3)
            )
            """)
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(Agent agent);

    @Update("""
            UPDATE `User`
            SET token = #{token},
                updatedAt = NOW(3)
            WHERE id = #{id}
            """)
    int updateToken(@Param("id") Integer id, @Param("token") String token);

    @Update("""
            <script>
            UPDATE `User`
            SET updatedAt = NOW(3)
            <if test="nickname != null">, nickname = #{nickname}</if>
            <if test="age != null">, age = #{age}</if>
            <if test="gender != null">, gender = #{gender}, sex = #{gender}</if>
            <if test="occupation != null">, occupation = #{occupation}</if>
            <if test="interestsJson != null">, interests_json = #{interestsJson}</if>
            <if test="favoriteGenres != null">, favorite_genres = #{favoriteGenres}</if>
            <if test="dislikedGenres != null">, disliked_genres = #{dislikedGenres}</if>
            <if test="email != null">, email = #{email}</if>
            WHERE id = #{id}
              AND is_active = true
            </script>
            """)
    int updateProfile(@Param("id") Integer id,
                      @Param("nickname") String nickname,
                      @Param("age") Integer age,
                      @Param("gender") Integer gender,
                      @Param("occupation") String occupation,
                      @Param("interestsJson") String interestsJson,
                      @Param("favoriteGenres") String favoriteGenres,
                      @Param("dislikedGenres") String dislikedGenres,
                      @Param("email") String email);
}