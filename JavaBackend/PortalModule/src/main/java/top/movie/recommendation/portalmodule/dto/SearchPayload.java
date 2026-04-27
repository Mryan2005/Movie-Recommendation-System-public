package top.movie.recommendation.portalmodule.dto;

import java.util.List;

public record SearchPayload(
        String query,
        String type,
        List<SearchResultItem> results
) {
}
