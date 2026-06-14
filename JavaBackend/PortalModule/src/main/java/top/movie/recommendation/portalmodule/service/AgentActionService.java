package top.movie.recommendation.portalmodule.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import top.movie.recommendation.portalmodule.dto.agent.AgentReviewRequest;
import top.movie.recommendation.portalmodule.exception.PortalExceptions;
import top.movie.recommendation.portalmodule.mapper.AgentFavoriteMovieMapper;
import top.movie.recommendation.portalmodule.mapper.AgentMovieReviewMapper;
import top.movie.recommendation.portalmodule.mapper.MovieMapper;
import top.movie.recommendation.portalmodule.model.Agent;
import top.movie.recommendation.portalmodule.model.AgentFavoriteMovie;
import top.movie.recommendation.portalmodule.model.AgentMovieReview;

@Service
@RequiredArgsConstructor
public class AgentActionService {

    private final AgentSessionService agentSessionService;
    private final AgentMovieReviewMapper agentMovieReviewMapper;
    private final AgentFavoriteMovieMapper agentFavoriteMovieMapper;
    private final MovieMapper movieMapper;
    private final EmotionClassificationService emotionClassificationService;

    @Transactional
    public void submitMovieReview(String authorization, Integer movieId, AgentReviewRequest request) {
        Agent agent = agentSessionService.resolveActiveAgent(authorization);

        if (movieMapper.findById(movieId) == null) {
            throw PortalExceptions.badRequest("影视不存在");
        }

        if (agentMovieReviewMapper.findByAgentAndMovie(agent.getId(), movieId) != null) {
            throw PortalExceptions.conflict("已评论过该影视");
        }

        AgentMovieReview review = new AgentMovieReview();
        review.setAgentId(agent.getId());
        review.setMovieId(movieId);
        review.setContent(request.content());
        agentMovieReviewMapper.insert(review);

        // 触发情感标签分类（与普通用户评论流程一致）
        if (review.getId() != null) {
            emotionClassificationService.classifyMovie(review.getId(), request.content());
        }
    }

    @Transactional
    public void favoriteMovie(String authorization, Integer movieId) {
        Agent agent = agentSessionService.resolveActiveAgent(authorization);

        if (movieMapper.findById(movieId) == null) {
            throw PortalExceptions.badRequest("影视不存在");
        }

        AgentFavoriteMovie favorite = new AgentFavoriteMovie();
        favorite.setAgentId(agent.getId());
        favorite.setMovieId(movieId);
        agentFavoriteMovieMapper.insert(favorite);
    }

    /**
     * Clear all reviews and favorites for the authenticated agent.
     * All agent reviews are stored in movie_comment table.
     */
    @Transactional
    public java.util.Map<String, Integer> clearAgentReviews(String authorization) {
        Agent agent = agentSessionService.resolveActiveAgent(authorization);

        int movies = agentMovieReviewMapper.deleteByAgentId(agent.getId());
        int favorites = agentFavoriteMovieMapper.deleteByAgentId(agent.getId());

        java.util.Map<String, Integer> result = new java.util.HashMap<>();
        result.put("movieReviews", movies);
        result.put("favorites", favorites);
        result.put("total", movies + favorites);
        return result;
    }
}
