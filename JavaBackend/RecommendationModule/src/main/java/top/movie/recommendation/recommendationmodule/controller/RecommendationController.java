package top.movie.recommendation.recommendationmodule.controller;

import com.fasterxml.jackson.databind.JsonNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.*;
import top.movie.recommendation.recommendationmodule.dto.ApiResponse;
import top.movie.recommendation.recommendationmodule.service.RecommendationService;

/**
 * 推荐接口 — 对外暴露 REST API.
 */
@RestController
@RequestMapping("/api")
public class RecommendationController {

    private static final Logger log = LoggerFactory.getLogger(RecommendationController.class);

    private final RecommendationService recommendationService;

    public RecommendationController(RecommendationService recommendationService) {
        this.recommendationService = recommendationService;
    }

    /**
     * 获取个性化推荐.
     *
     * @param userId 用户 ID
     * @param topK   Top-K 数量（默认 20）
     */
    @GetMapping("/recommendations")
    public ApiResponse<JsonNode> getRecommendations(
            @RequestParam int userId,
            @RequestParam(defaultValue = "20") int topK
    ) {
        log.info("Recommendation request: userId={}, topK={}", userId, topK);
        JsonNode result = recommendationService.getRecommendations(userId, topK);

        if (result.has("error")) {
            return ApiResponse.error(500, result.get("error").asText());
        }
        return ApiResponse.ok(result);
    }

    /**
     * 健康检查.
     */
    @GetMapping("/health")
    public ApiResponse<String> health() {
        boolean pythonHealthy = recommendationService.isHealthy();
        if (pythonHealthy) {
            return ApiResponse.ok("RecommendationModule is healthy");
        }
        return ApiResponse.error(503, "Python inference server is not reachable");
    }
}
