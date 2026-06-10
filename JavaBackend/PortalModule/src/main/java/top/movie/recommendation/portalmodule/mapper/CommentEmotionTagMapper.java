package top.movie.recommendation.portalmodule.mapper;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import top.movie.recommendation.portalmodule.model.CommentEmotionTag;

import java.util.List;

/**
 * 评论情感标签 Mapper。
 */
@Mapper
public interface CommentEmotionTagMapper {

    @Insert("""
            INSERT INTO `CommentEmotionTag` (comment_id, comment_type, sentiment, emotion_category, confidence, raw_response, created_at)
            VALUES (#{commentId}, #{commentType}, #{sentiment}, #{emotionCategory}, #{confidence}, #{rawResponse}, NOW(3))
            """)
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(CommentEmotionTag tag);

    @Delete("DELETE FROM `CommentEmotionTag` WHERE comment_id = #{commentId} AND comment_type = #{commentType}")
    int deleteByCommentId(@Param("commentId") Integer commentId, @Param("commentType") String commentType);

    @Select("""
            SELECT id, comment_id AS commentId, comment_type AS commentType,
                   emotion_category AS emotionCategory, confidence,
                   raw_response AS rawResponse, created_at AS createdAt
            FROM `CommentEmotionTag`
            WHERE comment_id = #{commentId} AND comment_type = #{commentType}
            ORDER BY created_at DESC
            """)
    List<CommentEmotionTag> findByCommentId(@Param("commentId") Integer commentId,
                                            @Param("commentType") String commentType);

    @Select("""
            SELECT emotion_category AS emotionCategory, COUNT(*) AS cnt
            FROM `CommentEmotionTag`
            WHERE comment_id IN (
                SELECT id FROM `movie_comment` WHERE user_id = #{userId}
            )
            GROUP BY emotion_category
            ORDER BY cnt DESC
            """)
    List<UserEmotionStat> countByUserId(@Param("userId") Integer userId);

    /** 用户情感偏好统计（非实体，仅用于聚合查询） */
    record UserEmotionStat(String emotionCategory, int cnt) {}
}
