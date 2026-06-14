package top.movie.recommendation.portalmodule.mapper;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import top.movie.recommendation.portalmodule.model.UserMovieList;

import java.util.List;

@Mapper
public interface UserMovieListMapper {

    @Select("SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = DATABASE() AND table_name = 'UserMovieList'")
    int hasMovieListTable();

    @Update("""
            CREATE TABLE IF NOT EXISTS `UserMovieList` (
              `id` INTEGER NOT NULL AUTO_INCREMENT,
              `user_id` INTEGER NOT NULL,
              `name` VARCHAR(255) NOT NULL,
              `createdAt` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
              `updatedAt` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
              UNIQUE INDEX `UserMovieList_user_id_name_key`(`user_id`, `name`),
              PRIMARY KEY (`id`)
            ) DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci
            """)
    int createMovieListTableIfMissing();

    @Select("SELECT * FROM `UserMovieList` WHERE user_id = #{userId} ORDER BY updatedAt DESC, id DESC")
    List<UserMovieList> findByUserId(@Param("userId") Integer userId);

    @Select("SELECT * FROM `UserMovieList` WHERE id = #{id} AND user_id = #{userId} LIMIT 1")
    UserMovieList findByIdAndUserId(@Param("id") Integer id, @Param("userId") Integer userId);

    @Select("SELECT COUNT(*) FROM `UserMovieList` WHERE user_id = #{userId} AND LOWER(name) = LOWER(#{name})")
    int countByUserAndName(@Param("userId") Integer userId, @Param("name") String name);

    @Insert("""
            INSERT INTO `UserMovieList` (user_id, name)
            VALUES (#{userId}, #{name})
            """)
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(UserMovieList list);

    @Update("""
            UPDATE `UserMovieList`
            SET name = #{name},
                updatedAt = NOW(3)
            WHERE id = #{id}
              AND user_id = #{userId}
            """)
    int updateName(@Param("id") Integer id, @Param("userId") Integer userId, @Param("name") String name);

    @Delete("DELETE FROM `UserMovieList` WHERE id = #{id} AND user_id = #{userId}")
    int deleteById(@Param("id") Integer id, @Param("userId") Integer userId);

    @Delete("DELETE FROM `UserMovieList` WHERE user_id = #{userId}")
    int deleteByUserId(@Param("userId") Integer userId);
}
