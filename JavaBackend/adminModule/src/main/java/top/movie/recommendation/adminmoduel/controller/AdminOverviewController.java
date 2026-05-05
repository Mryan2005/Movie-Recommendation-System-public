package top.movie.recommendation.adminmoduel.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import top.movie.recommendation.adminmoduel.dto.AdminOverviewResponse;
import top.movie.recommendation.adminmoduel.dto.ApiResponse;
import top.movie.recommendation.adminmoduel.service.AdminOverviewService;

@RestController
@RequestMapping("/api/admin")
public class AdminOverviewController {
    private final AdminOverviewService adminOverviewService;

    public AdminOverviewController(AdminOverviewService adminOverviewService) {
        this.adminOverviewService = adminOverviewService;
    }

    @GetMapping("/overview")
    public ApiResponse<AdminOverviewResponse> overview() {
        return ApiResponse.success(adminOverviewService.getOverview());
    }
}
