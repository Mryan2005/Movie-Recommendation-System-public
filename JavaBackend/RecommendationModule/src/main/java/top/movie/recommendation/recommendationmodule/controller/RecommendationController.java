package top.movie.recommendation.recommendationmodule.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import top.movie.recommendation.recommendationmodule.dto.ApiResponse;
import top.movie.recommendation.recommendationmodule.service.RecommendationService;

import java.util.Map;

/**
 * 推荐接口 — 对外暴露 REST API.
 */
@RestController
@RequestMapping("/api")
public class RecommendationController {

    private final RecommendationService recommendationService;

    public RecommendationController(RecommendationService recommendationService) {
        this.recommendationService = recommendationService;
    }

    /**
     * 获取个性化推荐.
     *
     * @param userId 用户 ID
     * @param topK   推荐数量，必须为正数，默认 20
     * @param type   可选电影类型
     */
    @GetMapping("/recommendations")
    public ApiResponse<Map<String, Object>> getRecommendations(
            @RequestParam int userId,
            @RequestParam(defaultValue = "20") int topK,
            @RequestParam(required = false) String type
    ) {
        if (topK <= 0) {
            return ApiResponse.error(400, "topK must be positive");
        }
        Map<String, Object> result = recommendationService.getRecommendations(userId, topK, type);

        if (result.containsKey("error")) {
            return ApiResponse.error(500, (String) result.get("error"));
        }
        return ApiResponse.ok(result);
    }

    /**
     * 健康检查 — 检查 Java 本地 DJL 模型加载状态（无需依赖 Python 微服务运行）.
     */
    @GetMapping("/health")
    public ApiResponse<String> health() {
        boolean healthy = recommendationService.isHealthy();
        if (healthy) {
            return ApiResponse.ok("RecommendationModule is healthy (DJL PyTorch model is loaded)");
        }
        return ApiResponse.error(503, "DJL PyTorch model is not loaded properly");
    }
}
