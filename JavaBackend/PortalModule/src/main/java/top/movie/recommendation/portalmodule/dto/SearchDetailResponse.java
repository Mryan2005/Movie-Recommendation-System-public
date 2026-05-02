package top.movie.recommendation.portalmodule.dto;

public record SearchDetailResponse(
        boolean success,
        String code,
        String message,
        SearchDetail data
) {
    public static SearchDetailResponse ok(SearchDetail data) {
        return new SearchDetailResponse(true, "OK", "详情查询成功", data);
    }

    public static SearchDetailResponse error(String code, String message) {
        return new SearchDetailResponse(false, code, message, null);
    }
}
