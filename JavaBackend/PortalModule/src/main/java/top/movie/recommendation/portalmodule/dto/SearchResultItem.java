package top.movie.recommendation.portalmodule.dto;

public record SearchResultItem(
        String id,
        String type,
        String title,
        String subtitle,
        String description,
        String imageUrl,
        String targetPath
) {
}
