package top.movie.recommendation.portalmodule.dto;

public record SearchResponse(
        boolean success,
        String code,
        String message,
        SearchPayload data
) {
    public static SearchResponse ok(SearchPayload data) {
        return new SearchResponse(true, "OK", "搜索成功", data);
    }

    public static SearchResponse error(String code, String message) {
        return new SearchResponse(false, code, message, null);
    }
}
