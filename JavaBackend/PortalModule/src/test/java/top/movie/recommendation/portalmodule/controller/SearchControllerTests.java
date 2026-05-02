package top.movie.recommendation.portalmodule.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import top.movie.recommendation.portalmodule.dto.SearchDetailResponse;
import top.movie.recommendation.portalmodule.service.SearchService;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

class SearchControllerTests {
    @Test
    void returnsNotFoundWhenDetailIdDoesNotExist() {
        SearchController controller = controller();

        ResponseEntity<SearchDetailResponse> response = controller.detail("movie", "missing-id");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().code()).isEqualTo("SEARCH_DETAIL_NOT_FOUND");
    }

    @Test
    void returnsServiceUnavailableWhenSearchDataIsMissing() throws IOException {
        String originalUserDir = System.getProperty("user.dir");
        Path emptyDir = Files.createTempDirectory("missing-search-data");
        try {
            System.setProperty("user.dir", emptyDir.toString());
            SearchController controller = controller();

            ResponseEntity<SearchDetailResponse> response = controller.detail("movie", "any-id");

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
            assertThat(response.getBody()).isNotNull();
            assertThat(response.getBody().code()).isEqualTo("SEARCH_DATA_UNAVAILABLE");
        } finally {
            System.setProperty("user.dir", originalUserDir);
        }
    }

    private SearchController controller() {
        return new SearchController(new SearchService(new ObjectMapper()));
    }
}
