package top.movie.recommendation.adminmoduel.dto;

import lombok.Data;
import java.util.List;

@Data
public class AdminOverviewResponse {
    private AdminOverviewSummary summary;
    private List<OverviewChartItem> movieTypeDistribution;
    private List<OverviewChartItem> userRegistrations;
}
