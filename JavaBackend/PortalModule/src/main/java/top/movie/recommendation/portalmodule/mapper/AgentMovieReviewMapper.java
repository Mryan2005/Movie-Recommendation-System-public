package top.movie.recommendation.portalmodule.mapper;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import top.movie.recommendation.portalmodule.model.AgentMovieReview; // 👈 确保导入了该模型类

@Mapper
public interface AgentMovieReviewMapper {

    @Select("""
            SELECT
                id,
                user_id AS agentId,     -- 👈 映射关系：将 user_id 映射给代码中的 agentId
                movie_id AS movieId,
                content,
                created_at AS createdAt
            FROM `movie_comment`        -- 👈 重定向到已有的 movie_comment 表
            WHERE user_id = #{agentId}
              AND movie_id = #{movieId}
            LIMIT 1
            """)
    AgentMovieReview findByAgentAndMovie(@Param("agentId") Integer agentId, @Param("movieId") Integer movieId);

    @Insert("""
            INSERT INTO `movie_comment` (  -- 👈 写入到已有的 movie_comment 表
                user_id,
                movie_id,
                rating,                 -- 👈 补上真实评论表需要的评分，默认给 3 分
                content,
                is_blocked,
                created_at
            ) VALUES (
                #{agentId},             -- 👈 MyBatis 会自动读取入参 review 中的 agentId 属性
                #{movieId},             -- 👈 MyBatis 会自动读取入参 review 中的 movieId 属性
                3,
                #{content},             -- 👈 MyBatis 会自动读取入参 review 中的 content 属性
                false,
                NOW(3)
            )
            """)
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(AgentMovieReview review); // 👈 核心修复：修改参数为 AgentMovieReview 实体对象，对齐业务代码

    @Delete("""
            DELETE FROM `movie_comment`
            WHERE user_id = #{agentId}
            """)
    int deleteByAgentId(@Param("agentId") Integer agentId);
}