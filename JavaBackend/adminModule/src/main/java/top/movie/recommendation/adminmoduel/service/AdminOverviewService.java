package top.movie.recommendation.adminmoduel.service;

import org.springframework.stereotype.Service;
import top.movie.recommendation.adminmoduel.dto.AdminOverviewResponse;
import top.movie.recommendation.adminmoduel.dto.AdminOverviewSummary;
import top.movie.recommendation.adminmoduel.dto.OverviewChartItem;
import top.movie.recommendation.adminmoduel.mapper.AdminOverviewMapper;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class AdminOverviewService {
    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ISO_DATE;
    private static final ZoneId DEFAULT_ZONE = ZoneId.of("Asia/Shanghai");
    private static final String UNKNOWN_LABEL = "未知";
    private final AdminOverviewMapper adminOverviewMapper;

    public AdminOverviewService(AdminOverviewMapper adminOverviewMapper) {
        this.adminOverviewMapper = adminOverviewMapper;
    }

    public AdminOverviewResponse getOverview() {
        AdminOverviewSummary summary = new AdminOverviewSummary();
        summary.setMovieCount(adminOverviewMapper.countMovies());
        summary.setUserCount(adminOverviewMapper.countUsers());
        summary.setActorCount(adminOverviewMapper.countActors());
        summary.setAdminCount(adminOverviewMapper.countAdmins());

        AdminOverviewResponse response = new AdminOverviewResponse();
        response.setSummary(summary);
        List<OverviewChartItem> movieTypes = adminOverviewMapper.countMoviesByMainType();
        List<OverviewChartItem> registrations = adminOverviewMapper.countUserRegistrationsByDay();
        response.setMovieTypeDistribution(normalizeMovieTypes(movieTypes == null ? List.of() : movieTypes));
        response.setUserRegistrations(normalizeRegistrations(registrations == null ? List.of() : registrations));
        return response;
    }

    private List<OverviewChartItem> normalizeMovieTypes(List<OverviewChartItem> raw) {
        List<OverviewChartItem> normalized = new ArrayList<>();
        for (OverviewChartItem item : raw) {
            OverviewChartItem normalizedItem = new OverviewChartItem();
            normalizedItem.setLabel(item.getLabel() == null || item.getLabel().isBlank() ? UNKNOWN_LABEL : item.getLabel());
            normalizedItem.setValue(item.getValue() == null ? 0 : item.getValue());
            normalized.add(normalizedItem);
        }
        return normalized;
    }

    private List<OverviewChartItem> normalizeRegistrations(List<OverviewChartItem> raw) {
        Map<String, Integer> lookup = new HashMap<>();
        for (OverviewChartItem item : raw) {
            if (item.getLabel() != null) {
                lookup.put(item.getLabel(), item.getValue() == null ? 0 : item.getValue());
            }
        }
        List<OverviewChartItem> normalized = new ArrayList<>();
        LocalDate today = LocalDate.now(DEFAULT_ZONE);
        for (int i = 6; i >= 0; i--) {
            LocalDate date = today.minusDays(i);
            String label = DATE_FORMATTER.format(date);
            OverviewChartItem item = new OverviewChartItem();
            item.setLabel(label);
            item.setValue(lookup.getOrDefault(label, 0));
            normalized.add(item);
        }
        return normalized;
    }
}
