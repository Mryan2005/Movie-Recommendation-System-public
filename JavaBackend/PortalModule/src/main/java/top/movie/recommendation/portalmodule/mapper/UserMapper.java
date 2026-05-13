package top.movie.recommendation.portalmodule.mapper;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import top.movie.recommendation.portalmodule.model.User;

@Mapper
public interface UserMapper {

    @Select("""
            SELECT
                id,
                username,
                nickname,
                password,
                email,
                sex,
                age,
                avatar,
                createdAt,
                updatedAt,
                city,
                personal_signature AS personalSignature,
                isDeleted AS isDeleted,
                self_introduction AS selfIntroduction
            FROM `User`
            WHERE isDeleted = false
              AND (username = #{account} OR email = #{account})
            LIMIT 1
            """)
    User findActiveByAccount(@Param("account") String account);

    @Select("""
            SELECT
                id,
                username,
                nickname,
                password,
                email,
                sex,
                age,
                avatar,
                createdAt,
                updatedAt,
                city,
                personal_signature AS personalSignature,
                isDeleted AS isDeleted,
                self_introduction AS selfIntroduction
            FROM `User`
            WHERE isDeleted = false
              AND id = #{id}
            LIMIT 1
            """)
    User findActiveById(@Param("id") Integer id);

    @Select("SELECT COUNT(*) FROM `User` WHERE username = #{username} AND isDeleted = false")
    int countActiveByUsername(@Param("username") String username);

    @Select("SELECT COUNT(*) FROM `User` WHERE email = #{email} AND isDeleted = false")
    int countActiveByEmail(@Param("email") String email);

    @Insert("""
            INSERT INTO `User` (
                username,
                nickname,
                password,
                email,
                sex,
                age,
                avatar,
                createdAt,
                updatedAt,
                city,
                personal_signature,
                isDeleted,
                self_introduction
            ) VALUES (
                #{username},
                #{nickname},
                #{password},
                #{email},
                #{sex},
                #{age},
                #{avatar},
                NOW(3),
                NOW(3),
                #{city},
                #{personalSignature},
                false,
                #{selfIntroduction}
            )
            """)
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(User user);

    @Update("""
            UPDATE `User`
            SET nickname = #{nickname},
                sex = #{sex},
                age = #{age},
                avatar = #{avatar},
                city = #{city},
                personal_signature = #{personalSignature},
                self_introduction = #{selfIntroduction},
                updatedAt = NOW(3)
            WHERE id = #{id}
              AND isDeleted = false
            """)
    int updateProfile(User user);

    @Update("""
            UPDATE `User`
            SET password = #{password},
                updatedAt = NOW(3)
            WHERE id = #{id}
              AND isDeleted = false
            """)
    int updatePassword(@Param("id") Integer id, @Param("password") String password);
}
