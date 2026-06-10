package top.movie.recommendation.portalmodule.mapper;

import org.apache.ibatis.annotations.*;
import top.movie.recommendation.portalmodule.model.CharacterComment;
import java.util.List;

@Mapper
public interface CharacterCommentMapper {

    @Insert("INSERT INTO `CharacterComment` (user_id, character_id, rating, content, created_at) VALUES (#{userId}, #{characterId}, #{rating}, #{content}, NOW(3))")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(CharacterComment comment);

    @Select("<script>SELECT mc.id, mc.user_id AS userId, mc.character_id AS characterId, mc.rating, mc.content, mc.is_blocked AS isBlocked, mc.created_at AS createdAt, u.username, u.nickname, COALESCE(lc.cnt,0) AS likesCount, IF(cul.user_id IS NOT NULL, TRUE, FALSE) AS likedByCurrentUser, ect.emotion_category AS emotionTag, ect.sentiment AS sentiment FROM `CharacterComment` mc JOIN `User` u ON u.id = mc.user_id LEFT JOIN (SELECT comment_id, COUNT(*) AS cnt FROM `CharacterCommentLike` GROUP BY comment_id) lc ON lc.comment_id = mc.id LEFT JOIN `CharacterCommentLike` cul ON cul.comment_id = mc.id AND cul.user_id = #{currentUserId} LEFT JOIN `CommentEmotionTag` ect ON ect.comment_id = mc.id AND ect.comment_type = 'character' AND ect.id = (SELECT MAX(id) FROM `CommentEmotionTag` WHERE comment_id = mc.id AND comment_type = 'character') WHERE mc.character_id = #{characterId} AND mc.is_blocked = FALSE <if test='sort == \"hottest\"'>ORDER BY likesCount DESC, mc.created_at DESC</if><if test='sort != \"hottest\"'>ORDER BY mc.created_at DESC</if></script>")
    List<CharacterComment> findByCharacterId(@Param("characterId") Integer characterId, @Param("sort") String sort, @Param("currentUserId") Integer currentUserId);

    @Insert("INSERT IGNORE INTO `CharacterCommentLike` (user_id, comment_id, created_at) VALUES (#{userId}, #{commentId}, NOW(3))")
    int insertLike(@Param("userId") Integer userId, @Param("commentId") Integer commentId);

    @Delete("DELETE FROM `CharacterCommentLike` WHERE user_id = #{userId} AND comment_id = #{commentId}")
    int deleteLike(@Param("userId") Integer userId, @Param("commentId") Integer commentId);

    @Select("SELECT COUNT(*) > 0 FROM `CharacterCommentLike` WHERE user_id = #{userId} AND comment_id = #{commentId}")
    boolean existsLike(@Param("userId") Integer userId, @Param("commentId") Integer commentId);

    @Select("SELECT id, user_id AS userId, character_id AS characterId, rating, content, created_at AS createdAt FROM `CharacterComment` WHERE id = #{id}")
    CharacterComment findById(@Param("id") Integer id);

    @Delete("DELETE FROM `CharacterComment` WHERE id = #{id}")
    int deleteById(@Param("id") Integer id);
}
