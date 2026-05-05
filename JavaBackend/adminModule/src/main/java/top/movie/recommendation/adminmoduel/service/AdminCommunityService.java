package top.movie.recommendation.adminmoduel.service;

import org.springframework.stereotype.Service;
import top.movie.recommendation.adminmoduel.dto.AdminActorRatingRecord;
import top.movie.recommendation.adminmoduel.dto.AdminAnimeCharacterRatingRecord;
import top.movie.recommendation.adminmoduel.dto.AdminMovieRatingRecord;
import top.movie.recommendation.adminmoduel.mapper.UserRateActorMapper;
import top.movie.recommendation.adminmoduel.mapper.UserRateAnimeCharacterMapper;
import top.movie.recommendation.adminmoduel.mapper.UserRateMovieMapper;

import java.util.List;

@Service
public class AdminCommunityService {
    private final UserRateMovieMapper userRateMovieMapper;
    private final UserRateActorMapper userRateActorMapper;
    private final UserRateAnimeCharacterMapper userRateAnimeCharacterMapper;

    public AdminCommunityService(UserRateMovieMapper userRateMovieMapper,
                                 UserRateActorMapper userRateActorMapper,
                                 UserRateAnimeCharacterMapper userRateAnimeCharacterMapper) {
        this.userRateMovieMapper = userRateMovieMapper;
        this.userRateActorMapper = userRateActorMapper;
        this.userRateAnimeCharacterMapper = userRateAnimeCharacterMapper;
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
}
