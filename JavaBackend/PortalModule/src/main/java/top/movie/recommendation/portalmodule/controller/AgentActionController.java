package top.movie.recommendation.portalmodule.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;
import top.movie.recommendation.portalmodule.dto.ApiResponse;
import top.movie.recommendation.portalmodule.dto.agent.AgentReviewRequest;
import top.movie.recommendation.portalmodule.service.AgentActionService;

@RestController
@RequestMapping("/api/agent")
@RequiredArgsConstructor
public class AgentActionController {

    private final AgentActionService agentActionService;

    @PostMapping("/movies/{movieId}/reviews")
    public ApiResponse<Void> submitMovieReview(
            @PathVariable Integer movieId,
            @Valid @RequestBody AgentReviewRequest request,
            @RequestHeader(HttpHeaders.AUTHORIZATION) String authorization) {
        agentActionService.submitMovieReview(authorization, movieId, request);
        return ApiResponse.ok("评论已提交", null);
    }

    @PostMapping("/movies/{movieId}/favorite")
    public ApiResponse<Void> favoriteMovie(
            @PathVariable Integer movieId,
            @RequestHeader(HttpHeaders.AUTHORIZATION) String authorization) {
        agentActionService.favoriteMovie(authorization, movieId);
        return ApiResponse.ok("已收藏影视", null);
    }

    @DeleteMapping("/reviews")
    public ApiResponse<Map<String, Integer>> clearReviews(
            @RequestHeader(HttpHeaders.AUTHORIZATION) String authorization) {
        Map<String, Integer> result = agentActionService.clearAgentReviews(authorization);
        return ApiResponse.ok("已清空该代理的所有评论和收藏", result);
    }
}
