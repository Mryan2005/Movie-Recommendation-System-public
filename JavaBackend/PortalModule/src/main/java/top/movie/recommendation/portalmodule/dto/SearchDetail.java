package top.movie.recommendation.portalmodule.dto;

import java.util.List;

public record SearchDetail(
        String id,
        String type,
        String title,
        String subtitle,
        String description,
        String imageUrl,
        String targetPath,
        String sourceUrl,
        List<String> tags,
        List<DetailFact> facts,
        List<DetailRelation> relatedMovies,
        List<DetailRelation> relatedActors,
        List<DetailRelation> relatedRoles
) {
}
