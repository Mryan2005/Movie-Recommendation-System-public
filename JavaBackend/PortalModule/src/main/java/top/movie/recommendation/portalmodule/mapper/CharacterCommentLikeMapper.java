package top.movie.recommendation.portalmodule.mapper;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface CharacterCommentLikeMapper {

    @Delete("DELETE FROM `CharacterCommentLike` WHERE comment_id = #{commentId}")
    int deleteByCommentId(@Param("commentId") Integer commentId);
}
