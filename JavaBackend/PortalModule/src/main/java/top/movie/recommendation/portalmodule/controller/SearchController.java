package top.movie.recommendation.portalmodule.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import top.movie.recommendation.portalmodule.dto.SearchPayload;
import top.movie.recommendation.portalmodule.dto.SearchResponse;
import top.movie.recommendation.portalmodule.service.SearchService;

@RestController
@RequestMapping("/api/search")
public class SearchController {
    private final SearchService searchService;

    public SearchController(SearchService searchService) {
        this.searchService = searchService;
    }

    @GetMapping
    public SearchResponse search(
            @RequestParam(defaultValue = "") String q,
            @RequestParam(defaultValue = "all") String type
    ) {
        String normalizedQuery = q == null ? "" : q.trim();
        String normalizedType = searchService.normalizeType(type);
        return SearchResponse.ok(new SearchPayload(
                normalizedQuery,
                normalizedType,
                searchService.search(normalizedQuery, normalizedType)
        ));
    }
}
