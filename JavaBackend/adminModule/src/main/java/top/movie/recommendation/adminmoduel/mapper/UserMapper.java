package top.movie.recommendation.adminmoduel.mapper;

import org.apache.ibatis.annotations.Delete;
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

    @Select("SELECT * FROM `User` ORDER BY id DESC LIMIT #{offset}, #{limit}")
    List<User> findPage(@Param("offset") int offset, @Param("limit") int limit);

    @Select("SELECT COUNT(*) FROM `User`")
    int countAll();

    @Select("SELECT COUNT(*) FROM `User` WHERE username LIKE CONCAT('%', #{keyword}, '%')")
    int countByUsername(@Param("keyword") String keyword);

    @Select("SELECT * FROM `User` WHERE username LIKE CONCAT('%', #{keyword}, '%') ORDER BY id DESC LIMIT #{offset}, #{limit}")
    List<User> searchByUsername(@Param("keyword") String keyword, @Param("offset") int offset, @Param("limit") int limit);

    @Delete("<script>DELETE FROM `User` WHERE id IN <foreach collection='ids' item='id' open='(' separator=',' close=')'>#{id}</foreach></script>")
    int deleteByIds(@Param("ids") List<Integer> ids);

    @Delete("<script>DELETE FROM UserFavoriteMovie WHERE user_id IN <foreach collection='ids' item='id' open='(' separator=',' close=')'>#{id}</foreach></script>")
    int deleteFavoriteRefs(@Param("ids") List<Integer> ids);

    @Delete("<script>DELETE FROM UserRateMovie WHERE user_id IN <foreach collection='ids' item='id' open='(' separator=',' close=')'>#{id}</foreach></script>")
    int deleteMovieRatingRefs(@Param("ids") List<Integer> ids);

    @Delete("<script>DELETE FROM UserRateActor WHERE user_id IN <foreach collection='ids' item='id' open='(' separator=',' close=')'>#{id}</foreach></script>")
    int deleteActorRatingRefs(@Param("ids") List<Integer> ids);

    @Delete("<script>DELETE FROM UserRateAnimeCharacter WHERE user_id IN <foreach collection='ids' item='id' open='(' separator=',' close=')'>#{id}</foreach></script>")
    int deleteCharRatingRefs(@Param("ids") List<Integer> ids);
}
