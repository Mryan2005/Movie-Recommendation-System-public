package top.movie.recommendation.portalmodule.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import top.movie.recommendation.portalmodule.model.Movie;

import java.util.List;

@Mapper
public interface MovieMapper {

    @Select("SELECT * FROM `Movie` WHERE id = #{id}")
    Movie findById(@Param("id") Integer id);

    @Select("SELECT * FROM `Movie` ORDER BY id DESC LIMIT #{limit} OFFSET #{offset}")
    List<Movie> findPage(@Param("offset") int offset, @Param("limit") int limit);

    @Select("SELECT COUNT(*) FROM `Movie`")
    long countAll();

    @Select("""
            <script>
            SELECT id FROM `Movie`
            WHERE id IN
            <foreach collection="ids" item="id" open="(" separator="," close=")">
                #{id}
            </foreach>
            </script>
            """)
    List<Integer> findExistingIds(@Param("ids") List<Integer> ids);
}
