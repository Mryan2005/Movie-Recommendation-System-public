package top.movie.recommendation.adminmoduel.mapper;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import top.movie.recommendation.adminmoduel.entity.Movie;

import java.util.List;

@Mapper
public interface MovieMapper {

    @Select("SELECT * FROM Movie ORDER BY id DESC")
    List<Movie> findAll();

    @Select("SELECT * FROM Movie WHERE id = #{id}")
    Movie findById(@Param("id") Integer id);

    @Insert("INSERT INTO Movie (url, title, poster_image_url, main_type, synopsis, celebrities, director, writer, `cast`, " +
            "genre, country_region, language, seasons, episodes, runtime, aka, imdb, release_premiere) " +
            "VALUES (#{url}, #{title}, #{posterImageUrl}, #{mainType}, #{synopsis}, #{celebrities}, #{director}, #{writer}, " +
            "#{cast}, #{genre}, #{countryRegion}, #{language}, #{seasons}, #{episodes}, #{runtime}, #{aka}, #{imdb}, #{releasePremiere})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insertMovie(Movie movie);

    @Update("UPDATE Movie SET url = #{url}, title = #{title}, poster_image_url = #{posterImageUrl}, main_type = #{mainType}, " +
            "synopsis = #{synopsis}, celebrities = #{celebrities}, director = #{director}, writer = #{writer}, `cast` = #{cast}, " +
            "genre = #{genre}, country_region = #{countryRegion}, language = #{language}, seasons = #{seasons}, episodes = #{episodes}, " +
            "runtime = #{runtime}, aka = #{aka}, imdb = #{imdb}, release_premiere = #{releasePremiere} WHERE id = #{id}")
    int updateMovie(Movie movie);

    @Delete("DELETE FROM Movie WHERE id = #{id}")
    int deleteById(@Param("id") Integer id);
}
