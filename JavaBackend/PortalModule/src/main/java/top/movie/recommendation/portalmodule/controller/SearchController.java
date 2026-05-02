package top.movie.recommendation.portalmodule.controller;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import top.movie.recommendation.portalmodule.dto.SearchDetailResponse;
import top.movie.recommendation.portalmodule.dto.SearchPayload;
import top.movie.recommendation.portalmodule.dto.SearchResponse;
import top.movie.recommendation.portalmodule.service.SearchService;

@RestController
@RequestMapping("/api/search")
public class SearchController {
    private static final Logger log = LoggerFactory.getLogger(SearchController.class);

    private final SearchService searchService;

    public SearchController(SearchService searchService) {
        this.searchService = searchService;
    }

    @GetMapping
    public ResponseEntity<SearchResponse> search(
            @RequestParam(defaultValue = "") String q,
            @RequestParam(defaultValue = "all") String type
    ) {
        String normalizedQuery = q == null ? "" : q.trim();
        String normalizedType = searchService.normalizeType(type);
        try {
            return ResponseEntity.ok(SearchResponse.ok(new SearchPayload(
                    normalizedQuery,
                    normalizedType,
                    searchService.search(normalizedQuery, normalizedType)
            )));
        } catch (SearchService.SearchDataUnavailableException e) {
            log.warn("Search data unavailable: {}", e.getMessage());
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(SearchResponse.error("SEARCH_DATA_UNAVAILABLE", "搜索数据暂时不可用，请稍后再试"));
        }
    }

    @GetMapping("/{type}/{id}")
    public ResponseEntity<SearchDetailResponse> detail(
            @PathVariable String type,
            @PathVariable String id
    ) {
        try {
            return ResponseEntity.ok(SearchDetailResponse.ok(searchService.getDetail(type, id)));
        } catch (SearchService.SearchDetailNotFoundException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(SearchDetailResponse.error("SEARCH_DETAIL_NOT_FOUND", "未找到对应详情"));
        } catch (SearchService.SearchDataUnavailableException e) {
            log.warn("Search detail data unavailable: {}", e.getMessage());
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(SearchDetailResponse.error("SEARCH_DATA_UNAVAILABLE", "搜索数据暂时不可用，请稍后再试"));
        }
    }
}
