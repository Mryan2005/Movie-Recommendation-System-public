package top.movie.recommendation.adminmoduel.mapper;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import top.movie.recommendation.adminmoduel.entity.User;

import java.util.List;

@Mapper
public interface UserMapper {

    @Select("SELECT * FROM `User` WHERE isDeleted = 0 ORDER BY id DESC")
    List<User> findAllActive();

    @Select("SELECT * FROM `User` WHERE id = #{id} AND isDeleted = 0")
    User findById(@Param("id") Integer id);

    @Insert("INSERT INTO `User` (username, nickname, password, email, sex, age, avatar, createdAt, updatedAt, city, " +
            "personal_signature, isDeleted, self_introduction) " +
            "VALUES (#{username}, #{nickname}, #{password}, #{email}, #{sex}, #{age}, #{avatar}, #{createdAt}, #{updatedAt}, " +
            "#{city}, #{personalSignature}, #{isDeleted}, #{selfIntroduction})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insertUser(User user);

    @Update("UPDATE `User` SET username = #{username}, nickname = #{nickname}, password = #{password}, email = #{email}, " +
            "sex = #{sex}, age = #{age}, avatar = #{avatar}, updatedAt = #{updatedAt}, city = #{city}, " +
            "personal_signature = #{personalSignature}, self_introduction = #{selfIntroduction} WHERE id = #{id}")
    int updateUser(User user);

    @Update("UPDATE `User` SET isDeleted = 1, updatedAt = #{updatedAt} WHERE id = #{id}")
    int softDeleteById(@Param("id") Integer id, @Param("updatedAt") java.time.LocalDateTime updatedAt);
}
