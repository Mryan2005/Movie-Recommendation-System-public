package top.movie.recommendation.portalmodule.dto;

public record DetailRelation(
        String id,
        String type,
        String title,
        String subtitle,
        String imageUrl,
        String targetPath
) {
}
