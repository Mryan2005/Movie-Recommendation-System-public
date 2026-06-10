package top.movie.recommendation.adminmoduel.mapper;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import top.movie.recommendation.adminmoduel.dto.AdminActorRatingRecord;

import java.util.List;

@Mapper
public interface UserRateActorMapper {

    @Select("SELECT ura.user_id, u.username, ura.actor_id, a.name AS actorName, " +
            "ura.rating, ura.rationale, ura.isBlocked " +
            "FROM UserRateActor ura " +
            "INNER JOIN User u ON u.id = ura.user_id " +
            "INNER JOIN Actor a ON a.id = ura.actor_id " +
            "ORDER BY ura.actor_id DESC")
    List<AdminActorRatingRecord> findAll();

    @Select("SELECT ura.user_id, u.username, ura.actor_id, a.name AS actorName, " +
            "ura.rating, ura.rationale, ura.isBlocked " +
            "FROM UserRateActor ura " +
            "INNER JOIN User u ON u.id = ura.user_id " +
            "INNER JOIN Actor a ON a.id = ura.actor_id " +
            "ORDER BY ura.actor_id DESC LIMIT #{offset}, #{limit}")
    List<AdminActorRatingRecord> findPage(@Param("offset") int offset, @Param("limit") int limit);

    @Select("SELECT COUNT(*) FROM UserRateActor")
    int countAll();

    @Delete("DELETE FROM UserRateActor WHERE user_id = #{userId} AND actor_id = #{actorId}")
    int deleteByCompositeKey(@Param("userId") Integer userId, @Param("actorId") Integer actorId);

    @Update("UPDATE UserRateActor SET isBlocked = #{isBlocked} WHERE user_id = #{userId} AND actor_id = #{actorId}")
    int updateBlocked(@Param("userId") Integer userId,
                      @Param("actorId") Integer actorId,
                      @Param("isBlocked") Boolean isBlocked);

    @Select("<script>SELECT ura.user_id, u.username, u.nickname, ura.actor_id, a.name AS actorName, ura.rating, ura.rationale, ura.isBlocked FROM UserRateActor ura INNER JOIN User u ON u.id = ura.user_id INNER JOIN Actor a ON a.id = ura.actor_id <where><if test='keyword != null and keyword != \"\"'>AND (u.username LIKE CONCAT('%',#{keyword},'%') OR u.nickname LIKE CONCAT('%',#{keyword},'%') OR a.name LIKE CONCAT('%',#{keyword},'%'))</if><if test='ratingMin != null'>AND ura.rating &gt;= #{ratingMin}</if><if test='ratingMax != null'>AND ura.rating &lt;= #{ratingMax}</if><if test='isBlocked != null'>AND ura.isBlocked = #{isBlocked}</if></where>ORDER BY ura.actor_id DESC LIMIT #{offset}, #{size}</script>")
    List<AdminActorRatingRecord> searchPage(@Param("keyword") String keyword, @Param("ratingMin") Integer ratingMin, @Param("ratingMax") Integer ratingMax, @Param("isBlocked") Boolean isBlocked, @Param("offset") int offset, @Param("size") int size);

    @Select("<script>SELECT COUNT(*) FROM UserRateActor ura INNER JOIN User u ON u.id = ura.user_id INNER JOIN Actor a ON a.id = ura.actor_id <where><if test='keyword != null and keyword != \"\"'>AND (u.username LIKE CONCAT('%',#{keyword},'%') OR u.nickname LIKE CONCAT('%',#{keyword},'%') OR a.name LIKE CONCAT('%',#{keyword},'%'))</if><if test='ratingMin != null'>AND ura.rating &gt;= #{ratingMin}</if><if test='ratingMax != null'>AND ura.rating &lt;= #{ratingMax}</if><if test='isBlocked != null'>AND ura.isBlocked = #{isBlocked}</if></where></script>")
    int countSearch(@Param("keyword") String keyword, @Param("ratingMin") Integer ratingMin, @Param("ratingMax") Integer ratingMax, @Param("isBlocked") Boolean isBlocked);
}
