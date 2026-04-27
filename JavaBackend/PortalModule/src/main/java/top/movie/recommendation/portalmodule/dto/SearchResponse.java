package top.movie.recommendation.portalmodule.dto;

public record SearchResponse(
        boolean success,
        String message,
        SearchPayload data
) {
    public static SearchResponse ok(SearchPayload data) {
        return new SearchResponse(true, "搜索成功", data);
    }
}
