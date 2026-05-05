package top.movie.recommendation.adminmoduel.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;
import top.movie.recommendation.adminmoduel.dto.OverviewChartItem;

import java.util.List;

@Mapper
public interface AdminOverviewMapper {

    @Select("SELECT COUNT(*) FROM `Movie`")
    int countMovies();

    @Select("SELECT COUNT(*) FROM `User` WHERE isDeleted = 0")
    int countUsers();

    @Select("SELECT COUNT(*) FROM `Actor`")
    int countActors();

    @Select("SELECT COUNT(*) FROM `Admin`")
    int countAdmins();

    @Select("SELECT main_type AS label, COUNT(*) AS value " +
            "FROM `Movie` GROUP BY main_type ORDER BY value DESC LIMIT 6")
    List<OverviewChartItem> countMoviesByMainType();

    @Select("SELECT DATE(`createdAt`) AS label, COUNT(*) AS value " +
            "FROM `User` WHERE isDeleted = 0 AND `createdAt` >= DATE_SUB(CURDATE(), INTERVAL 6 DAY) " +
            "GROUP BY DATE(`createdAt`) ORDER BY label")
    List<OverviewChartItem> countUserRegistrationsByDay();
}
