package top.movie.recommendation.portalmodule.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import top.movie.recommendation.portalmodule.dto.PageResponse;
import top.movie.recommendation.portalmodule.dto.PublicUserProfile;
import top.movie.recommendation.portalmodule.exception.PortalExceptions;
import top.movie.recommendation.portalmodule.mapper.ActorMapper;
import top.movie.recommendation.portalmodule.mapper.AnimeCharacterMapper;
import top.movie.recommendation.portalmodule.mapper.CharacterCommentLikeMapper;
import top.movie.recommendation.portalmodule.mapper.CharacterCommentMapper;
import top.movie.recommendation.portalmodule.mapper.CommentEmotionTagMapper;
import top.movie.recommendation.portalmodule.mapper.MovieCommentLikeMapper;
import top.movie.recommendation.portalmodule.mapper.MovieCommentMapper;
import top.movie.recommendation.portalmodule.mapper.MovieMapper;
import top.movie.recommendation.portalmodule.mapper.UserMapper;
import top.movie.recommendation.portalmodule.model.Actor;
import top.movie.recommendation.portalmodule.model.AnimeCharacter;
import top.movie.recommendation.portalmodule.model.CharacterComment;
import top.movie.recommendation.portalmodule.model.Movie;
import top.movie.recommendation.portalmodule.model.MovieComment;
import top.movie.recommendation.portalmodule.model.User;

import java.util.List;

@Service
@RequiredArgsConstructor
public class CatalogService {

    private static final int MAX_PAGE_SIZE = 100;

    private final MovieMapper movieMapper;
    private final AnimeCharacterMapper animeCharacterMapper;
    private final ActorMapper actorMapper;
    private final UserMapper userMapper;
    private final MovieCommentMapper movieCommentMapper;
    private final CharacterCommentMapper characterCommentMapper;
    private final CommentEmotionTagMapper commentEmotionTagMapper;
    private final MovieCommentLikeMapper movieCommentLikeMapper;
    private final CharacterCommentLikeMapper characterCommentLikeMapper;
    private final EmotionClassificationService emotionClassificationService;

    public PageResponse<Movie> listMovies(int page, int size) {
        int limitedSize = normalizeSize(size);
        int offset = normalizeOffset(page, limitedSize);
        List<Movie> items = movieMapper.findPage(offset, limitedSize);
        long total = movieMapper.countAll();
        return new PageResponse<>(items, total, page, limitedSize);
    }

    public PageResponse<Movie> searchMovies(String keyword, int page, int size) {
        int limitedSize = normalizeSize(size);
        int offset = normalizeOffset(page, limitedSize);
        List<Movie> items = movieMapper.searchByTitle(keyword, offset, limitedSize);
        long total = movieMapper.countByKeyword(keyword);
        return new PageResponse<>(items, total, page, limitedSize);
    }

    public PageResponse<Movie> searchMovies(String keyword,
                                            String genre,
                                            String genreExclude,
                                            String language,
                                            String mainType,
                                            String releaseYear,
                                            int page,
                                            int size) {
        int limitedSize = normalizeSize(size);
        int offset = normalizeOffset(page, limitedSize);
        List<Movie> items = movieMapper.searchWithFilters(
                normalizeQuery(keyword),
                normalizeQuery(genre),
                normalizeQuery(genreExclude),
                normalizeQuery(language),
                normalizeQuery(mainType),
                normalizeQuery(releaseYear),
                offset,
                limitedSize
        );
        long total = movieMapper.countWithFilters(
                normalizeQuery(keyword),
                normalizeQuery(genre),
                normalizeQuery(genreExclude),
                normalizeQuery(language),
                normalizeQuery(mainType),
                normalizeQuery(releaseYear)
        );
        return new PageResponse<>(items, total, page, limitedSize);
    }

    public List<Movie> latestReleasedMovies(int size) {
        int limitedSize = normalizeSize(size);
        return movieMapper.findLatestReleased(limitedSize);
    }

    public Movie movieDetail(Integer id) {
        Movie movie = movieMapper.findById(id);
        if (movie == null) {
            throw PortalExceptions.badRequest("电影不存在");
        }
        movie.setCastList(movieMapper.findCastByMovieId(id));
        return movie;
    }

    public PageResponse<AnimeCharacter> listAnimeCharacters(int page, int size) {
        int limitedSize = normalizeSize(size);
        int offset = normalizeOffset(page, limitedSize);
        List<AnimeCharacter> items = animeCharacterMapper.findPage(offset, limitedSize);
        long total = animeCharacterMapper.countAll();
        return new PageResponse<>(items, total, page, limitedSize);
    }

    public PageResponse<AnimeCharacter> searchAnimeCharacters(String keyword, int page, int size) {
        int limitedSize = normalizeSize(size);
        int offset = normalizeOffset(page, limitedSize);
        List<AnimeCharacter> items = animeCharacterMapper.searchByName(normalizeQuery(keyword), offset, limitedSize);
        long total = animeCharacterMapper.countByKeyword(normalizeQuery(keyword));
        return new PageResponse<>(items, total, page, limitedSize);
    }

    public AnimeCharacter animeCharacterDetail(Integer id) {
        AnimeCharacter character = animeCharacterMapper.findById(id);
        if (character == null) {
            throw PortalExceptions.badRequest("角色不存在");
        }
        Movie linkedMovie = animeCharacterMapper.findLinkedMovie(id);
        if (linkedMovie != null) {
            character.setMovieId(linkedMovie.getId());
            character.setMovieTitle(linkedMovie.getTitle());
        }
        return character;
    }

    public List<Movie> getLinkedMovies(Integer characterId) {
        return animeCharacterMapper.findLinkedMovies(characterId);
    }

    public void createCharacterComment(Integer userId, Integer characterId, Integer rating, String content) {
        CharacterComment c = new CharacterComment();
        c.setUserId(userId); c.setCharacterId(characterId); c.setRating(rating); c.setContent(content);
        characterCommentMapper.insert(c);
        emotionClassificationService.classifyCharacter(c.getId(), content);
    }
    public List<CharacterComment> listCharacterComments(Integer characterId, String sort, Integer currentUserId) {
        return characterCommentMapper.findByCharacterId(characterId, "hottest".equals(sort) ? "hottest" : "newest", currentUserId);
    }
    public boolean toggleCharacterCommentLike(Integer userId, Integer commentId) {
        if (characterCommentMapper.existsLike(userId, commentId)) { characterCommentMapper.deleteLike(userId, commentId); return false; }
        else { characterCommentMapper.insertLike(userId, commentId); return true; }
    }

    public List<AnimeCharacter> getCharactersByMovie(Integer movieId) {
        return animeCharacterMapper.findByMovieId(movieId);
    }

    public PageResponse<Actor> listActors(int page, int size) {
        int limitedSize = normalizeSize(size);
        int offset = normalizeOffset(page, limitedSize);
        List<Actor> items = actorMapper.findPage(offset, limitedSize);
        long total = actorMapper.countAll();
        return new PageResponse<>(items, total, page, limitedSize);
    }

    public PageResponse<Actor> searchActors(String keyword, int page, int size) {
        int limitedSize = normalizeSize(size);
        int offset = normalizeOffset(page, limitedSize);
        List<Actor> items = actorMapper.searchByName(normalizeQuery(keyword), offset, limitedSize);
        long total = actorMapper.countByKeyword(normalizeQuery(keyword));
        return new PageResponse<>(items, total, page, limitedSize);
    }

    public PageResponse<PublicUserProfile> searchUsers(String keyword, String city, int page, int size) {
        int limitedSize = normalizeSize(size);
        int offset = normalizeOffset(page, limitedSize);
        List<User> users = userMapper.searchPublicUsers(normalizeQuery(keyword), normalizeQuery(city), offset, limitedSize);
        long total = userMapper.countPublicUsers(normalizeQuery(keyword), normalizeQuery(city));
        List<PublicUserProfile> items = users.stream().map(PublicUserProfile::from).toList();
        return new PageResponse<>(items, total, page, limitedSize);
    }

    public Actor actorDetail(Integer id) {
        Actor actor = actorMapper.findById(id);
        if (actor == null) {
            throw PortalExceptions.badRequest("演员不存在");
        }
        actor.setFilmList(actorMapper.findFilmsByActorId(id));
        return actor;
    }

    public void createComment(Integer userId, Integer movieId, Integer rating, String content) {
        Movie movie = movieMapper.findById(movieId);
        if (movie == null) {
            throw PortalExceptions.badRequest("电影不存在");
        }
        MovieComment comment = new MovieComment();
        comment.setUserId(userId);
        comment.setMovieId(movieId);
        comment.setRating(rating);
        comment.setContent(content);
        movieCommentMapper.insert(comment);
        emotionClassificationService.classifyMovie(comment.getId(), content);
    }

    public List<MovieComment> listComments(Integer movieId, String sort, Integer currentUserId) {
        String safeSort = "hottest".equals(sort) ? "hottest" : "newest";
        return movieCommentMapper.findByMovieId(movieId, safeSort, currentUserId);
    }

    public boolean toggleCommentLike(Integer userId, Integer commentId) {
        if (movieCommentMapper.existsLike(userId, commentId)) {
            movieCommentMapper.deleteLike(userId, commentId);
            return false;
        } else {
            movieCommentMapper.insertLike(userId, commentId);
            return true;
        }
    }

    @Transactional
    public void deleteOwnComment(Integer userId, Integer commentId) {
        MovieComment comment = movieCommentMapper.findById(commentId);
        if (comment == null || !comment.getUserId().equals(userId)) {
            throw PortalExceptions.badRequest("只能删除自己的评论");
        }
        // 级联删除关联数据
        commentEmotionTagMapper.deleteByCommentId(commentId, "movie");
        try { movieCommentLikeMapper.deleteByCommentId(commentId); } catch (Exception ignored) {}
        movieCommentMapper.deleteById(commentId);
    }

    @Transactional
    public void deleteOwnCharacterComment(Integer userId, Integer commentId) {
        CharacterComment comment = characterCommentMapper.findById(commentId);
        if (comment == null || !comment.getUserId().equals(userId)) {
            throw PortalExceptions.badRequest("只能删除自己的评论");
        }
        // 级联删除关联数据
        commentEmotionTagMapper.deleteByCommentId(commentId, "character");
        try { characterCommentLikeMapper.deleteByCommentId(commentId); } catch (Exception ignored) {}
        characterCommentMapper.deleteById(commentId);
    }

    public List<MovieComment> listMyComments(Integer userId) {
        return movieCommentMapper.findByUserId(userId);
    }

    private int normalizeSize(int size) {
        if (size <= 0) {
            throw PortalExceptions.badRequest("分页大小必须大于 0");
        }
        return Math.min(size, MAX_PAGE_SIZE);
    }

    private int normalizeOffset(int page, int size) {
        if (page <= 0) {
            throw PortalExceptions.badRequest("页码必须大于 0");
        }
        return (page - 1) * size;
    }

    private String normalizeQuery(String query) {
        if (query == null) {
            return null;
        }
        String trimmed = query.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
