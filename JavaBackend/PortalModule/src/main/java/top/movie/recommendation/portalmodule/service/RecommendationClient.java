package top.movie.recommendation.portalmodule.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

/**
 * 推荐服务客户端 — 调用 RecommendationModule 的 REST API.
 */
@Service
public class RecommendationClient {

    private static final Logger log = LoggerFactory.getLogger(RecommendationClient.class);

    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;

    @Value("${recommendation.server.url:http://localhost:8082}")
    private String serverUrl;

    public RecommendationClient() {
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();
        this.objectMapper = new ObjectMapper();
    }

    /**
     * 获取用户推荐.
     */
    public JsonNode getRecommendations(int userId, int topK) {
        try {
            String url = serverUrl + "/api/recommendations?userId=" + userId + "&topK=" + topK;
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .timeout(Duration.ofSeconds(120))
                    .GET()
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

            if (response.statusCode() == 200) {
                JsonNode body = objectMapper.readTree(response.body());
                return body.get("data");  // ApiResponse.data
            } else {
                log.error("Recommendation server returned status {}", response.statusCode());
                return null;
            }
        } catch (Exception e) {
            log.error("Failed to call recommendation server", e);
            return null;
        }
    }
}
