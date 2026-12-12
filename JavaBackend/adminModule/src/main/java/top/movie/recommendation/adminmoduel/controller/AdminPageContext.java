package top.movie.recommendation.adminmoduel.controller;

import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.ui.Model;
import top.movie.recommendation.adminmoduel.service.AdminService;

/** 后台页面共用的会话、菜单与角色检查，和 /api/admin 的令牌认证相互独立。 */
@Component
@RequiredArgsConstructor
public class AdminPageContext {
    private final AdminService adminService;

    void apply(Model model, HttpSession session, String activeNav) {
        Object username = session.getAttribute("adminUsername");
        model.addAttribute("adminUsername", username == null ? "管理员" : username.toString());
        model.addAttribute("activeNav", activeNav);
        Integer adminId = getAdminId(session);
        model.addAttribute("adminRoles", adminService.getRoleNamesByAdminId(adminId));
    }

    Integer getAdminId(HttpSession session) {
        Object adminId = session.getAttribute("adminId");
        if (adminId instanceof Integer id) {
            return id;
        }
        return null;
    }

    /** 返回需要跳转的登录页，返回 null 时方可继续读写业务数据。 */
    String guardAccess(HttpSession session, String... requiredRoles) {
        Integer adminId = getAdminId(session);
        if (adminId == null) {
            return "redirect:/admin/login";
        }
        if (adminService.isSuperAdmin(adminId)) {
            return null;
        }
        if (requiredRoles != null && requiredRoles.length > 0 && !adminService.hasAnyRole(adminId, requiredRoles)) {
            return "redirect:/admin/login?error=权限不足";
        }
        return null;
    }
}
