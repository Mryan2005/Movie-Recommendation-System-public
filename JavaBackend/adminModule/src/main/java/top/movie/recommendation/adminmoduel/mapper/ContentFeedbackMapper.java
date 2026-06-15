package top.movie.recommendation.adminmoduel.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import top.movie.recommendation.adminmoduel.entity.ContentFeedback;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface ContentFeedbackMapper {

    @Select("""
            SELECT
                cf.id,
                cf.user_id AS userId,
                cf.target_type AS targetType,
                cf.target_id AS targetId,
                cf.target_name AS targetName,
                cf.content,
                cf.status,
                cf.created_at AS createdAt,
                cf.updated_at AS updatedAt,
                cf.resolved_by AS resolvedBy,
                cf.resolved_at AS resolvedAt,
                u.username,
                u.nickname
            FROM `ContentFeedback` cf
            LEFT JOIN `User` u ON u.id = cf.user_id
            WHERE cf.status = #{status}
            ORDER BY cf.created_at DESC
            LIMIT #{offset}, #{size}
            """)
    List<ContentFeedback> findByStatus(@Param("status") int status,
                                       @Param("offset") int offset,
                                       @Param("size") int size);

    @Select("SELECT COUNT(*) FROM `ContentFeedback` WHERE status = #{status}")
    int countByStatus(@Param("status") int status);

    @Select("""
            SELECT
                cf.id,
                cf.user_id AS userId,
                cf.target_type AS targetType,
                cf.target_id AS targetId,
                cf.target_name AS targetName,
                cf.content,
                cf.status,
                cf.created_at AS createdAt,
                cf.updated_at AS updatedAt,
                cf.resolved_by AS resolvedBy,
                cf.resolved_at AS resolvedAt,
                u.username,
                u.nickname
            FROM `ContentFeedback` cf
            LEFT JOIN `User` u ON u.id = cf.user_id
            WHERE cf.id = #{id}
            """)
    ContentFeedback findById(@Param("id") Integer id);

    @Update("""
            UPDATE `ContentFeedback`
            SET status = 1,
                resolved_by = #{adminId},
                resolved_at = #{resolvedAt},
                updated_at = NOW(3)
            WHERE id = #{id}
            """)
    int resolve(@Param("id") Integer id,
                @Param("adminId") Integer adminId,
                @Param("resolvedAt") LocalDateTime resolvedAt);
}
