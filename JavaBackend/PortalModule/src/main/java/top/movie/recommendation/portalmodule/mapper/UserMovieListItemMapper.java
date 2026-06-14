package top.movie.recommendation.portalmodule.mapper;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import top.movie.recommendation.portalmodule.model.UserMovieListItem;

import java.util.List;

@Mapper
public interface UserMovieListItemMapper {

    @Select("SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = 'UserMovieListItem' AND column_name = 'list_id'")
    int hasListIdColumn();

    @Select("SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = 'UserMovieListItem' AND column_name = 'user_id'")
    int hasLegacyUserIdColumn();

    @Select("SELECT COUNT(*) FROM information_schema.statistics WHERE table_schema = DATABASE() AND table_name = 'UserMovieListItem' AND index_name = 'UserMovieListItem_list_id_movie_id_key'")
    int hasListMovieUniqueIndex();

    @Update("ALTER TABLE `UserMovieListItem` ADD COLUMN `list_id` INTEGER NULL")
    int addListIdColumn();

    @Update("""
            INSERT IGNORE INTO `UserMovieList` (`user_id`, `name`)
            SELECT DISTINCT `user_id`, '默认片单'
            FROM `UserMovieListItem`
            WHERE `user_id` IS NOT NULL
            """)
    int seedDefaultListsFromLegacyItems();

    @Update("""
            UPDATE `UserMovieListItem` i
            JOIN (
              SELECT user_id, MIN(id) AS list_id
              FROM `UserMovieList`
              GROUP BY user_id
            ) l ON l.user_id = i.user_id
            SET i.list_id = l.list_id
            WHERE i.list_id IS NULL
            """)
    int backfillListIdFromLegacyUserId();

    @Update("ALTER TABLE `UserMovieListItem` MODIFY COLUMN `user_id` INTEGER NULL DEFAULT NULL")
    int makeLegacyUserIdColumnNullable();

    @Update("CREATE UNIQUE INDEX `UserMovieListItem_list_id_movie_id_key` ON `UserMovieListItem`(`list_id`, `movie_id`)")
    int createListMovieUniqueIndex();

    @Select("""
            SELECT i.*
            FROM `UserMovieListItem` i
            JOIN `UserMovieList` l ON l.id = i.list_id
            WHERE l.user_id = #{userId}
            ORDER BY i.updatedAt DESC, i.id DESC
            """)
    List<UserMovieListItem> findByUserId(@Param("userId") Integer userId);

    @Select("SELECT COUNT(*) FROM `UserMovieListItem` WHERE list_id = #{listId} AND movie_id = #{movieId}")
    int countByListAndMovie(@Param("listId") Integer listId, @Param("movieId") Integer movieId);

    @Insert("""
            INSERT INTO `UserMovieListItem` (list_id, movie_id, note, createdAt, updatedAt)
            VALUES (#{listId}, #{movieId}, #{note}, NOW(3), NOW(3))
            """)
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(UserMovieListItem item);

    @Update("""
            UPDATE `UserMovieListItem`
            SET note = #{note},
                updatedAt = NOW(3)
            WHERE id = #{id}
              AND list_id IN (
                SELECT id FROM `UserMovieList` WHERE user_id = #{userId}
              )
            """)
    int updateNote(@Param("id") Integer id, @Param("userId") Integer userId, @Param("note") String note);

    @Delete("""
            DELETE FROM `UserMovieListItem`
            WHERE id = #{id}
              AND list_id IN (
                SELECT id FROM `UserMovieList` WHERE user_id = #{userId}
              )
            """)
    int deleteById(@Param("id") Integer id, @Param("userId") Integer userId);

    @Delete("DELETE FROM `UserMovieListItem` WHERE list_id = #{listId}")
    int deleteByListId(@Param("listId") Integer listId);

    @Delete("DELETE FROM `UserMovieListItem` WHERE list_id IN (SELECT id FROM `UserMovieList` WHERE user_id = #{userId})")
    int deleteByUserId(@Param("userId") Integer userId);
}
