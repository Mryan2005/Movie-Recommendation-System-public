package top.movie.recommendation.portalmodule.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import top.movie.recommendation.portalmodule.dto.SearchDetail;
import top.movie.recommendation.portalmodule.dto.SearchResultItem;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SearchServiceTests {
    private final SearchService searchService = new SearchService(new ObjectMapper());

    @Test
    void searchesMoviesFromCrawlerData() {
        List<SearchResultItem> results = searchService.search("夜樱", "movie");

        assertThat(results)
                .isNotEmpty()
                .allMatch(item -> "movie".equals(item.type()))
                .anySatisfy(item -> {
                    assertThat(item.title()).contains("夜樱");
                    assertThat(item.imageUrl()).isNotBlank();
                    assertThat(item.targetPath()).startsWith("/movie/");
                });
    }

    @Test
    void getsMovieDetailFromCrawlerData() {
        SearchResultItem result = searchService.search("夜樱", "movie").get(0);

        SearchDetail detail = searchService.getDetail("movie", result.id());

        assertThat(detail.type()).isEqualTo("movie");
        assertThat(detail.title()).contains("夜樱");
        assertThat(detail.imageUrl()).isNotBlank();
        assertThat(detail.relatedActors()).isNotEmpty();
    }

    @Test
    void searchesActorsFromMovieCelebrities() {
        List<SearchResultItem> results = searchService.search("川岛零士", "actor");

        assertThat(results)
                .isNotEmpty()
                .allMatch(item -> "actor".equals(item.type()))
                .anySatisfy(item -> {
                    assertThat(item.title()).isEqualTo("川岛零士");
                    assertThat(item.description()).contains("夜樱家的大作战");
                    assertThat(item.targetPath()).startsWith("/actor/");
                });
    }

    @Test
    void getsActorDetailFromMovieCelebrities() {
        SearchResultItem result = searchService.search("川岛零士", "actor").get(0);

        SearchDetail detail = searchService.getDetail("actor", result.id());

        assertThat(detail.type()).isEqualTo("actor");
        assertThat(detail.title()).isEqualTo("川岛零士");
        assertThat(detail.relatedMovies()).isNotEmpty();
        assertThat(detail.description()).contains("夜樱家的大作战");
    }

    @Test
    void searchesRolesFromCharacterData() {
        List<SearchResultItem> results = searchService.search("朝野太阳", "role");

        assertThat(results)
                .isNotEmpty()
                .allMatch(item -> "role".equals(item.type()))
                .anySatisfy(item -> {
                    assertThat(item.title()).contains("朝野太阳");
                    assertThat(item.imageUrl()).isNotBlank();
                    assertThat(item.targetPath()).startsWith("/role/");
                });
    }

    @Test
    void getsRoleDetailFromCharacterData() {
        SearchResultItem result = searchService.search("朝野太阳", "role").get(0);

        SearchDetail detail = searchService.getDetail("role", result.id());

        assertThat(detail.type()).isEqualTo("role");
        assertThat(detail.title()).contains("朝野太阳");
        assertThat(detail.imageUrl()).isNotBlank();
        assertThat(detail.facts()).isNotEmpty();
    }

    @Test
    void throwsNotFoundForMissingDetailId() {
        assertThatThrownBy(() -> searchService.getDetail("movie", "missing-id"))
                .isInstanceOf(SearchService.SearchDetailNotFoundException.class);
    }
}
