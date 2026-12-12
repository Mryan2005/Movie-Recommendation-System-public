package top.movie.recommendation.adminmoduel.controller;

import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import top.movie.recommendation.adminmoduel.service.AdminFeedbackService;
import top.movie.recommendation.adminmoduel.service.AdminService;

@Controller
@RequestMapping("/admin")
@RequiredArgsConstructor
public class AdminFeedbackPageController {
    private final AdminPageContext context;
    private final AdminFeedbackService adminFeedbackService;

    @GetMapping("/feedback")
    public String feedback(@RequestParam(value = "tab", defaultValue = "pending") String tab,
                          @RequestParam(value = "page", defaultValue = "1") int page,
                          @RequestParam(value = "size", defaultValue = "20") int size,
                          Model model, HttpSession session) {
        String redirect = context.guardAccess(session, AdminService.ROLE_CONTENT_ADMIN);
        if (redirect != null) return redirect;
        String activeNav = "resolved".equals(tab) ? "feedback-resolved" : "feedback-pending";
        context.apply(model, session, activeNav);
        int status = "resolved".equals(tab) ? 1 : 0;
        model.addAttribute("feedbacks", adminFeedbackService.getFeedbacksByStatus(status, page, size));
        int total = adminFeedbackService.countByStatus(status);
        model.addAttribute("totalCount", total);
        model.addAttribute("totalPages", Math.max(1, (int) Math.ceil((double) total / size)));
        model.addAttribute("currentPage", page);
        model.addAttribute("pageSize", size);
        model.addAttribute("tab", tab);
        return "admin/feedback";
    }

    @PostMapping("/feedback/{id}/resolve")
    public String resolveFeedback(@PathVariable("id") Integer id,
                                  HttpSession session,
                                  RedirectAttributes redirectAttributes) {
        String redirect = context.guardAccess(session, AdminService.ROLE_CONTENT_ADMIN);
        if (redirect != null) return redirect;
        Integer adminId = context.getAdminId(session);
        if (!adminFeedbackService.resolveFeedback(id, adminId)) {
            redirectAttributes.addFlashAttribute("errorMessage", "标记已解决失败");
        } else {
            redirectAttributes.addFlashAttribute("successMessage", "已标记为已解决");
        }
        return "redirect:/admin/feedback?tab=pending";
    }
}
