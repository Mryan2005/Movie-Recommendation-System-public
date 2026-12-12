package top.movie.recommendation.adminmoduel.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;
import top.movie.recommendation.adminmoduel.entity.Movie;
import top.movie.recommendation.adminmoduel.service.AdminMovieService;

@Controller
@RequestMapping("/admin/movies")
public class AdminMoviePageController extends AdminCatalogPageController<Movie> {
    public AdminMoviePageController(AdminPageContext context, AdminMovieService service) {
        super(context, new AdminCrudPage("movies", "movie", "影视"),
                new Queries<>(service::getMovies, service::getTotalCount, service::searchMovies,
                        service::getSearchCount, service::getMovie),
                new Actions<>(Movie::new, service::createMovie, service::updateMovie,
                        service::deleteMovie, service::deleteMovies, service::importCsv));
    }

    @Override
    void setId(Movie item, Integer id) {
        item.setId(id);
    }
}
