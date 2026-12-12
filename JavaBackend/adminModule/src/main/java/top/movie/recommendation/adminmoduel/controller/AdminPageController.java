package top.movie.recommendation.adminmoduel.controller;

import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import top.movie.recommendation.adminmoduel.dto.AdminOverviewResponse;
import top.movie.recommendation.adminmoduel.dto.OverviewChartItem;
import top.movie.recommendation.adminmoduel.entity.Admin;
import top.movie.recommendation.adminmoduel.service.AdminOverviewService;
import top.movie.recommendation.adminmoduel.service.AdminService;

import java.util.List;

@Controller
@RequestMapping("/admin")
@RequiredArgsConstructor
public class AdminPageController {
    private final AdminService adminService;
    private final AdminOverviewService adminOverviewService;
    private final AdminPageContext context;

    @GetMapping("/login")
    public String loginPage(@RequestParam(value = "error", required = false) String error, Model model) {
        model.addAttribute("errorMessage", error);
        return "admin/login";
    }

    @PostMapping("/login")
    public String login(@RequestParam("username") String username,
                        @RequestParam("password") String password,
                        HttpSession session,
                        RedirectAttributes redirectAttributes) {
        if (!StringUtils.hasText(username) || !StringUtils.hasText(password)) {
            redirectAttributes.addAttribute("error", "请输入账号和密码");
            return "redirect:/admin/login";
        }
        Admin admin = adminService.authenticate(username, password);
        if (admin == null) {
            redirectAttributes.addAttribute("error", "账号或密码错误");
            return "redirect:/admin/login";
        }
        session.setAttribute("adminId", admin.getId());
        session.setAttribute("adminUsername", admin.getUsername());
        return "redirect:/admin/overview";
    }

    @PostMapping("/logout")
    public String logout(HttpSession session) {
        session.invalidate();
        return "redirect:/admin/login";
    }

    @GetMapping("/overview")
    public String overview(Model model, HttpSession session) {
        String redirect = context.guardAccess(session);
        if (redirect != null) return redirect;
        context.apply(model, session, "overview");
        AdminOverviewResponse overview = adminOverviewService.getOverview();
        model.addAttribute("overview", overview);
        model.addAttribute("movieTypeMax", getMaxValue(overview.getMovieTypeDistribution()));
        model.addAttribute("registrationMax", getMaxValue(overview.getUserRegistrations()));
        return "admin/overview";
    }

    private int getMaxValue(List<? extends OverviewChartItem> items) {
        if (items == null || items.isEmpty()) {
            return 1;
        }
        int maxValue = items.stream()
                .map(item -> item.getValue() == null ? 0 : item.getValue())
                .max(Integer::compareTo)
                .orElse(0);
        return Math.max(1, maxValue);
    }
}
