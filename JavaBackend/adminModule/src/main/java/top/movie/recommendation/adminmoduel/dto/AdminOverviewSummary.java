package top.movie.recommendation.adminmoduel.dto;

import lombok.Data;

@Data
public class AdminOverviewSummary {
    private int movieCount;
    private int userCount;
    private int actorCount;
    private int adminCount;
}
