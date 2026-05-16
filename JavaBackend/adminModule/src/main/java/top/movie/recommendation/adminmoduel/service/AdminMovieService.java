package top.movie.recommendation.adminmoduel.service;

import com.opencsv.CSVReader;
import com.opencsv.exceptions.CsvValidationException;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import top.movie.recommendation.adminmoduel.entity.Movie;
import top.movie.recommendation.adminmoduel.mapper.MovieMapper;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class AdminMovieService {
    private static final Logger log = LoggerFactory.getLogger(AdminMovieService.class);
    private static final int LEN_255 = 255;
    private static final int LEN_2048 = 2048;

    private final MovieMapper movieMapper;

    public AdminMovieService(MovieMapper movieMapper) {
        this.movieMapper = movieMapper;
    }

    public List<Movie> getMovies() {
        return movieMapper.findAll();
    }

    public List<Movie> getMovies(int page, int size) {
        return movieMapper.findPage((page - 1) * size, size);
    }

    public int getTotalCount() {
        return movieMapper.countAll();
    }

    public List<Movie> searchMovies(String keyword, int page, int size) {
        return movieMapper.searchByTitle(keyword, (page - 1) * size, size);
    }

    public int getSearchCount(String keyword) {
        return movieMapper.countByTitle(keyword);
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

    public int deleteMovies(List<Integer> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        movieMapper.deleteFavoriteRefs(ids);
        movieMapper.deleteRatingRefs(ids);
        movieMapper.deleteActorRefs(ids);
        movieMapper.deleteCharacterRefs(ids);
        return movieMapper.deleteByIds(ids);
    }

    public int importCsv(MultipartFile file) throws IOException, CsvValidationException {
        List<Movie> movies = new ArrayList<>();
        try (CSVReader reader = new CSVReader(new InputStreamReader(file.getInputStream(), "UTF-8"))) {
            String[] header = reader.readNext();
            if (header == null) {
                return 0;
            }
            Map<String, Integer> idx = buildHeaderIndex(header);
            String[] row;
            while ((row = reader.readNext()) != null) {
                Movie movie = mapRow(row, idx);
                if (!movie.getTitle().isBlank()) {
                    movies.add(movie);
                }
            }
        }
        int count = 0;
        for (Movie movie : movies) {
            if (movieMapper.insertMovie(movie) > 0) {
                count++;
            }
        }
        return count;
    }

    private Map<String, Integer> buildHeaderIndex(String[] header) {
        Map<String, Integer> idx = new HashMap<>();
        for (int i = 0; i < header.length; i++) {
            String h = header[i].trim();
            // Strip BOM if present
            if (h.startsWith("﻿")) {
                h = h.substring(1);
            }
            idx.put(h.toLowerCase(), i);
        }
        return idx;
    }

    private Movie mapRow(String[] row, Map<String, Integer> idx) {
        Movie m = new Movie();
        m.setUrl(getTrunc(row, idx, "url", LEN_2048));
        m.setTitle(getTrunc(row, idx, "title", LEN_2048));
        m.setPosterImageUrl(getTrunc(row, idx, "poster_image_url", LEN_2048));
        m.setMainType(getTrunc(row, idx, "main_type", LEN_255));
        m.setSynopsis(getVal(row, idx, "synopsis"));
        m.setCelebrities(getVal(row, idx, "celebrities"));
        m.setDirector(getTrunc(row, idx, "director", LEN_255));
        m.setWriter(getTrunc(row, idx, "writer", LEN_255));
        m.setCast(getVal(row, idx, "cast"));
        m.setGenre(getTrunc(row, idx, "genre", LEN_255));
        m.setCountryRegion(getTrunc(row, idx, "country_region", LEN_255));
        m.setLanguage(getTrunc(row, idx, "language", LEN_255));
        m.setSeasons(getIntValOrDefault(row, idx, "seasons", 0));
        m.setEpisodes(getIntValOrDefault(row, idx, "episodes", 0));
        m.setRuntime(getIntValOrDefault(row, idx, "runtime", 0));
        m.setAka(getVal(row, idx, "aka"));
        m.setImdb(getTrunc(row, idx, "imdb", LEN_255));
        m.setReleasePremiere(getTrunc(row, idx, "release_premiere", LEN_2048));
        return m;
    }

    private String getVal(String[] row, Map<String, Integer> idx, String col) {
        Integer i = idx.get(col);
        if (i == null || i >= row.length) {
            return "";
        }
        String v = row[i];
        return (v == null || v.isBlank()) ? "" : v.trim();
    }

    private String getTrunc(String[] row, Map<String, Integer> idx, String col, int maxLen) {
        String v = getVal(row, idx, col);
        if (v.length() > maxLen) {
            log.warn("Truncating column '{}' from {} to {} chars", col, v.length(), maxLen);
            return v.substring(0, maxLen);
        }
        return v;
    }

    private int getIntValOrDefault(String[] row, Map<String, Integer> idx, String col, int defaultValue) {
        String v = getVal(row, idx, col);
        if (v.isBlank()) {
            return defaultValue;
        }
        try {
            return Integer.parseInt(v);
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }
}
