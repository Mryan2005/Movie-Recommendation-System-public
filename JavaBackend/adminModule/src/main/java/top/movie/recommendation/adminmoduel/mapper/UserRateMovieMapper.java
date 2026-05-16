package top.movie.recommendation.adminmoduel.mapper;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import top.movie.recommendation.adminmoduel.dto.AdminMovieRatingRecord;

import java.util.List;

@Mapper
public interface UserRateMovieMapper {

    @Select("SELECT urm.user_id, u.username, urm.movie_id, m.title AS movieTitle, " +
            "urm.rating, urm.rationale, urm.isBlocked " +
            "FROM UserRateMovie urm " +
            "INNER JOIN User u ON u.id = urm.user_id " +
            "INNER JOIN Movie m ON m.id = urm.movie_id " +
            "ORDER BY urm.movie_id DESC")
    List<AdminMovieRatingRecord> findAll();

    @Select("SELECT urm.user_id, u.username, urm.movie_id, m.title AS movieTitle, " +
            "urm.rating, urm.rationale, urm.isBlocked " +
            "FROM UserRateMovie urm " +
            "INNER JOIN User u ON u.id = urm.user_id " +
            "INNER JOIN Movie m ON m.id = urm.movie_id " +
            "ORDER BY urm.movie_id DESC LIMIT #{offset}, #{limit}")
    List<AdminMovieRatingRecord> findPage(@Param("offset") int offset, @Param("limit") int limit);

    @Select("SELECT COUNT(*) FROM UserRateMovie")
    int countAll();

    @Delete("DELETE FROM UserRateMovie WHERE user_id = #{userId} AND movie_id = #{movieId}")
    int deleteByCompositeKey(@Param("userId") Integer userId, @Param("movieId") Integer movieId);

    @Update("UPDATE UserRateMovie SET isBlocked = #{isBlocked} WHERE user_id = #{userId} AND movie_id = #{movieId}")
    int updateBlocked(@Param("userId") Integer userId,
                      @Param("movieId") Integer movieId,
                      @Param("isBlocked") Boolean isBlocked);
}
