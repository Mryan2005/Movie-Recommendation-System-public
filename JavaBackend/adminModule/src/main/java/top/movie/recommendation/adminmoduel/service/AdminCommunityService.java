package top.movie.recommendation.adminmoduel.service;

import org.springframework.stereotype.Service;
import top.movie.recommendation.adminmoduel.dto.AdminActorRatingRecord;
import top.movie.recommendation.adminmoduel.dto.AdminAnimeCharacterRatingRecord;
import top.movie.recommendation.adminmoduel.dto.AdminMovieRatingRecord;
import top.movie.recommendation.adminmoduel.mapper.UserRateActorMapper;
import top.movie.recommendation.adminmoduel.mapper.UserRateAnimeCharacterMapper;
import top.movie.recommendation.adminmoduel.entity.MovieComment;
import top.movie.recommendation.adminmoduel.mapper.MovieCommentMapper;
import top.movie.recommendation.adminmoduel.mapper.UserRateMovieMapper;

import java.util.List;

@Service
public class AdminCommunityService {
    private final UserRateMovieMapper userRateMovieMapper;
    private final UserRateActorMapper userRateActorMapper;
    private final UserRateAnimeCharacterMapper userRateAnimeCharacterMapper;
    private final MovieCommentMapper movieCommentMapper;

    public AdminCommunityService(UserRateMovieMapper userRateMovieMapper,
                                 UserRateActorMapper userRateActorMapper,
                                 UserRateAnimeCharacterMapper userRateAnimeCharacterMapper,
                                 MovieCommentMapper movieCommentMapper) {
        this.userRateMovieMapper = userRateMovieMapper;
        this.userRateActorMapper = userRateActorMapper;
        this.userRateAnimeCharacterMapper = userRateAnimeCharacterMapper;
        this.movieCommentMapper = movieCommentMapper;
    }

    public List<AdminMovieRatingRecord> getMovieRatings() {
        return userRateMovieMapper.findAll();
    }

    public List<AdminActorRatingRecord> getActorRatings() {
        return userRateActorMapper.findAll();
    }

    public List<AdminAnimeCharacterRatingRecord> getAnimeCharacterRatings() {
        return userRateAnimeCharacterMapper.findAll();
    }

    public boolean updateMovieRatingBlocked(Integer userId, Integer movieId, boolean blocked) {
        if (userId == null || movieId == null) {
            return false;
        }
        return userRateMovieMapper.updateBlocked(userId, movieId, blocked) > 0;
    }

    public boolean deleteMovieRating(Integer userId, Integer movieId) {
        if (userId == null || movieId == null) return false;
        return userRateMovieMapper.deleteByCompositeKey(userId, movieId) > 0;
    }

    public boolean updateActorRatingBlocked(Integer userId, Integer actorId, boolean blocked) {
        if (userId == null || actorId == null) {
            return false;
        }
        return userRateActorMapper.updateBlocked(userId, actorId, blocked) > 0;
    }

    public boolean updateAnimeCharacterRatingBlocked(Integer userId, Integer animeCharacterId, boolean blocked) {
        if (userId == null || animeCharacterId == null) {
            return false;
        }
        return userRateAnimeCharacterMapper.updateBlocked(userId, animeCharacterId, blocked) > 0;
    }

    // Pagination methods
    public List<AdminMovieRatingRecord> getMovieRatings(int page, int size) {
        return userRateMovieMapper.findPage((page - 1) * size, size);
    }

    public int getMovieRatingCount() {
        return userRateMovieMapper.countAll();
    }

    public List<AdminActorRatingRecord> getActorRatings(int page, int size) {
        return userRateActorMapper.findPage((page - 1) * size, size);
    }

    public int getActorRatingCount() {
        return userRateActorMapper.countAll();
    }

    public List<AdminAnimeCharacterRatingRecord> getAnimeCharacterRatings(int page, int size) {
        return userRateAnimeCharacterMapper.findPage((page - 1) * size, size);
    }

    public int getAnimeCharacterRatingCount() {
        return userRateAnimeCharacterMapper.countAll();
    }

    // Batch operations
    public int batchBlockMovieRatings(List<String> pairs, boolean blocked) {
        int count = 0;
        for (String pair : pairs) {
            String[] parts = pair.split("_");
            if (parts.length == 2) {
                try {
                    int userId = Integer.parseInt(parts[0]);
                    int movieId = Integer.parseInt(parts[1]);
                    if (userRateMovieMapper.updateBlocked(userId, movieId, blocked) > 0) count++;
                } catch (NumberFormatException ignored) {}
            }
        }
        return count;
    }

    public int batchBlockActorRatings(List<String> pairs, boolean blocked) {
        int count = 0;
        for (String pair : pairs) {
            String[] parts = pair.split("_");
            if (parts.length == 2) {
                try {
                    int userId = Integer.parseInt(parts[0]);
                    int actorId = Integer.parseInt(parts[1]);
                    if (userRateActorMapper.updateBlocked(userId, actorId, blocked) > 0) count++;
                } catch (NumberFormatException ignored) {}
            }
        }
        return count;
    }

    public int batchBlockAnimeCharacterRatings(List<String> pairs, boolean blocked) {
        int count = 0;
        for (String pair : pairs) {
            String[] parts = pair.split("_");
            if (parts.length == 2) {
                try {
                    int userId = Integer.parseInt(parts[0]);
                    int characterId = Integer.parseInt(parts[1]);
                    if (userRateAnimeCharacterMapper.updateBlocked(userId, characterId, blocked) > 0) count++;
                } catch (NumberFormatException ignored) {}
            }
        }
        return count;
    }

    // ── Movie comments ──
    public List<MovieComment> getComments(int page, int size) {
        return movieCommentMapper.findPage((page - 1) * size, size);
    }

    public int getCommentCount() {
        return movieCommentMapper.countAll();
    }

    public boolean deleteComment(Integer id) {
        return movieCommentMapper.deleteById(id) > 0;
    }

    public boolean updateCommentBlocked(Integer id, boolean blocked) {
        return movieCommentMapper.updateBlocked(id, blocked) > 0;
    }

    public int batchDeleteComments(List<Integer> ids) {
        if (ids == null || ids.isEmpty()) return 0;
        return movieCommentMapper.deleteByIds(ids);
    }

    // ── Search ──
    public List<AdminMovieRatingRecord> searchMovieRatings(String keyword, Integer ratingMin, Integer ratingMax, Boolean isBlocked, int page, int size) {
        return userRateMovieMapper.searchPage(keyword, ratingMin, ratingMax, isBlocked, (page - 1) * size, size);
    }

    public int countMovieRatingsSearch(String keyword, Integer ratingMin, Integer ratingMax, Boolean isBlocked) {
        return userRateMovieMapper.countSearch(keyword, ratingMin, ratingMax, isBlocked);
    }

    public List<MovieComment> searchComments(String keyword, Integer ratingMin, Integer ratingMax, int page, int size) {
        return movieCommentMapper.searchPage(keyword, ratingMin, ratingMax, (page - 1) * size, size);
    }

    public int countCommentsSearch(String keyword, Integer ratingMin, Integer ratingMax) {
        return movieCommentMapper.countSearch(keyword, ratingMin, ratingMax);
    }

    // Actor / Character detail
    public List<AdminActorRatingRecord> searchActorRatings(String keyword, Integer ratingMin, Integer ratingMax, Boolean isBlocked, int page, int size) {
        return userRateActorMapper.searchPage(keyword, ratingMin, ratingMax, isBlocked, (page - 1) * size, size);
    }
    public int countActorRatingsSearch(String keyword, Integer ratingMin, Integer ratingMax, Boolean isBlocked) {
        return userRateActorMapper.countSearch(keyword, ratingMin, ratingMax, isBlocked);
    }
    public List<AdminAnimeCharacterRatingRecord> searchCharRatings(String keyword, Integer ratingMin, Integer ratingMax, Boolean isBlocked, int page, int size) {
        return userRateAnimeCharacterMapper.searchPage(keyword, ratingMin, ratingMax, isBlocked, (page - 1) * size, size);
    }
    public int countCharRatingsSearch(String keyword, Integer ratingMin, Integer ratingMax, Boolean isBlocked) {
        return userRateAnimeCharacterMapper.countSearch(keyword, ratingMin, ratingMax, isBlocked);
    }
    public boolean deleteActorRating(Integer userId, Integer actorId) {
        return userRateActorMapper.deleteByCompositeKey(userId, actorId) > 0;
    }
    public boolean deleteCharRating(Integer userId, Integer characterId) {
        return userRateAnimeCharacterMapper.deleteByCompositeKey(userId, characterId) > 0;
    }
}
