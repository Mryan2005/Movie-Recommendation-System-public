package top.movie.recommendation.adminmoduel.mapper;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import top.movie.recommendation.adminmoduel.entity.Actor;

import java.util.List;

@Mapper
public interface ActorMapper {

    @Select("SELECT * FROM Actor ORDER BY id DESC")
    List<Actor> findAll();

    @Select("SELECT * FROM Actor WHERE id = #{id}")
    Actor findById(@Param("id") Integer id);

    @Insert("INSERT INTO Actor (name, introduction, image_url) VALUES (#{name}, #{introduction}, #{imageUrl})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insertActor(Actor actor);

    @Update("UPDATE Actor SET name = #{name}, introduction = #{introduction}, image_url = #{imageUrl} WHERE id = #{id}")
    int updateActor(Actor actor);

    @Delete("DELETE FROM Actor WHERE id = #{id}")
    int deleteById(@Param("id") Integer id);
}
