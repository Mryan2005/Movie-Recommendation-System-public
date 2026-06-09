package top.movie.recommendation.portalmodule.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import top.movie.recommendation.portalmodule.dto.agent.AgentReviewRequest;
import top.movie.recommendation.portalmodule.exception.PortalExceptions;
import top.movie.recommendation.portalmodule.mapper.ActorMapper;
import top.movie.recommendation.portalmodule.mapper.AgentActorReviewMapper;
import top.movie.recommendation.portalmodule.mapper.AgentCharacterReviewMapper;
import top.movie.recommendation.portalmodule.mapper.AgentFavoriteMovieMapper;
import top.movie.recommendation.portalmodule.mapper.AgentMovieReviewMapper;
import top.movie.recommendation.portalmodule.mapper.AnimeCharacterMapper;
import top.movie.recommendation.portalmodule.mapper.MovieMapper;
import top.movie.recommendation.portalmodule.model.Agent;
import top.movie.recommendation.portalmodule.model.AgentActorReview;
import top.movie.recommendation.portalmodule.model.AgentCharacterReview;
import top.movie.recommendation.portalmodule.model.AgentFavoriteMovie;
import top.movie.recommendation.portalmodule.model.AgentMovieReview;

@Service
@RequiredArgsConstructor
public class AgentActionService {

    private final AgentSessionService agentSessionService;
    private final AgentMovieReviewMapper agentMovieReviewMapper;
    private final AgentActorReviewMapper agentActorReviewMapper;
    private final AgentCharacterReviewMapper agentCharacterReviewMapper;
    private final AgentFavoriteMovieMapper agentFavoriteMovieMapper;
    private final MovieMapper movieMapper;
    private final ActorMapper actorMapper;
    private final AnimeCharacterMapper animeCharacterMapper;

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
    }

    @Transactional
    public void submitActorReview(String authorization, Integer actorId, AgentReviewRequest request) {
        Agent agent = agentSessionService.resolveActiveAgent(authorization);

        if (actorMapper.findById(actorId) == null) {
            throw PortalExceptions.badRequest("演员不存在");
        }

        if (agentActorReviewMapper.findByAgentAndActor(agent.getId(), actorId) != null) {
            throw PortalExceptions.conflict("已评论过该演员");
        }

        AgentActorReview review = new AgentActorReview();
        review.setAgentId(agent.getId());
        review.setActorId(actorId);
        review.setContent(request.content());
        agentActorReviewMapper.insert(review);
    }

    @Transactional
    public void submitCharacterReview(String authorization, Integer characterId, AgentReviewRequest request) {
        Agent agent = agentSessionService.resolveActiveAgent(authorization);

        if (animeCharacterMapper.findById(characterId) == null) {
            throw PortalExceptions.badRequest("角色不存在");
        }

        if (agentCharacterReviewMapper.findByAgentAndCharacter(agent.getId(), characterId) != null) {
            throw PortalExceptions.conflict("已评论过该角色");
        }

        AgentCharacterReview review = new AgentCharacterReview();
        review.setAgentId(agent.getId());
        review.setCharacterId(characterId);
        review.setContent(request.content());
        agentCharacterReviewMapper.insert(review);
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
}
