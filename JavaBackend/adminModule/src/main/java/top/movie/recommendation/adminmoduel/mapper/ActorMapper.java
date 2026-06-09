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

    @Insert("INSERT IGNORE INTO Actor (name, introduction, image_url) VALUES (#{name}, #{introduction}, #{imageUrl})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insertActor(Actor actor);

    @Update("UPDATE Actor SET name = #{name}, introduction = #{introduction}, image_url = #{imageUrl} WHERE id = #{id}")
    int updateActor(Actor actor);

    @Delete("DELETE FROM Actor WHERE id = #{id}")
    int deleteById(@Param("id") Integer id);

    @Select("SELECT * FROM Actor ORDER BY id DESC LIMIT #{offset}, #{limit}")
    List<Actor> findPage(@Param("offset") int offset, @Param("limit") int limit);

    @Select("SELECT COUNT(*) FROM Actor")
    int countAll();

    @Select("SELECT COUNT(*) FROM Actor WHERE name LIKE CONCAT('%', #{keyword}, '%')")
    int countByName(@Param("keyword") String keyword);

    @Select("SELECT * FROM Actor WHERE name LIKE CONCAT('%', #{keyword}, '%') ORDER BY id DESC LIMIT #{offset}, #{limit}")
    List<Actor> searchByName(@Param("keyword") String keyword, @Param("offset") int offset, @Param("limit") int limit);

    @Delete("<script>DELETE FROM Actor WHERE id IN <foreach collection='ids' item='id' open='(' separator=',' close=')'>#{id}</foreach></script>")
    int deleteByIds(@Param("ids") List<Integer> ids);

    @Delete("<script>DELETE FROM UserRateActor WHERE actor_id IN <foreach collection='ids' item='id' open='(' separator=',' close=')'>#{id}</foreach></script>")
    int deleteRatingRefs(@Param("ids") List<Integer> ids);

    @Delete("<script>DELETE FROM MovieAndActor WHERE actor_id IN <foreach collection='ids' item='id' open='(' separator=',' close=')'>#{id}</foreach></script>")
    int deleteMovieRefs(@Param("ids") List<Integer> ids);
}
