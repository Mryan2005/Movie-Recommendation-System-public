package top.movie.recommendation.portalmodule.mapper;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import top.movie.recommendation.portalmodule.model.ContentFeedback;

@Mapper
public interface ContentFeedbackMapper {

    @Insert("""
            INSERT INTO `ContentFeedback` (user_id, target_type, target_id, target_name, content, status, created_at, updated_at)
            VALUES (#{userId}, #{targetType}, #{targetId}, #{targetName}, #{content}, 0, NOW(3), NOW(3))
            """)
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(ContentFeedback feedback);
}
