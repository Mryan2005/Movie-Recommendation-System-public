package top.movie.recommendation.adminmoduel.service;

import org.springframework.stereotype.Service;
import top.movie.recommendation.adminmoduel.entity.Movie;
import top.movie.recommendation.adminmoduel.mapper.MovieMapper;

import java.util.List;

@Service
public class AdminMovieService {
    private final MovieMapper movieMapper;

    public AdminMovieService(MovieMapper movieMapper) {
        this.movieMapper = movieMapper;
    }

    public List<Movie> getMovies() {
        return movieMapper.findAll();
    }

    public Movie getMovie(Integer id) {
        if (id == null) {
            return null;
        }
        return movieMapper.findById(id);
    }

    public boolean createMovie(Movie movie) {
        if (movie == null) {
            return false;
        }
        return movieMapper.insertMovie(movie) > 0;
    }

    public boolean updateMovie(Movie movie) {
        if (movie == null || movie.getId() == null) {
            return false;
        }
        return movieMapper.updateMovie(movie) > 0;
    }

    public boolean deleteMovie(Integer id) {
        if (id == null) {
            return false;
        }
        return movieMapper.deleteById(id) > 0;
    }
}
