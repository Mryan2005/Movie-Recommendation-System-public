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
import top.movie.recommendation.adminmoduel.entity.Admin;
import top.movie.recommendation.adminmoduel.entity.AdminRole;
import top.movie.recommendation.adminmoduel.service.AdminService;

import java.util.List;

@Controller
@RequestMapping("/admin/admins")
@RequiredArgsConstructor
public class AdminAccountPageController {
    private static final AdminCrudPage PAGE = new AdminCrudPage("admins", "admin", "管理员");

    private final AdminPageContext context;
    private final AdminService service;

    @GetMapping
    public String admins(@RequestParam(value = "page", defaultValue = "1") int page,
                         @RequestParam(value = "size", defaultValue = "20") int size,
                         @RequestParam(value = "keyword", required = false) String keyword,
                         Model model, HttpSession session) {
        String redirect = context.guardAccess(session, AdminService.ROLE_SUPER_ADMIN);
        if (redirect != null) return redirect;
        context.apply(model, session, PAGE.section());
        String query = AdminCrudPage.searchTerm(keyword);
        List<Admin> items = query == null
                ? service.getAdmins(page, size)
                : service.searchAdmins(query, page, size);
        int total = query == null ? service.getTotalCount() : service.getSearchCount(query);
        model.addAttribute("adminRoleMap", service.getAdminRoleNameMap(items));
        return PAGE.list(model, items, query, page, size, total);
    }

    @PostMapping("/batch-delete")
    public String batchDeleteAdmins(@RequestParam("ids") List<Integer> ids, HttpSession session,
                                    RedirectAttributes flash) {
        String redirect = context.guardAccess(session, AdminService.ROLE_SUPER_ADMIN);
        if (redirect != null) return redirect;
        return PAGE.batchDelete(flash, ids, service::deleteAdmins);
    }

    @GetMapping("/new")
    public String newAdmin(Model model, HttpSession session) {
        String redirect = context.guardAccess(session, AdminService.ROLE_SUPER_ADMIN);
        if (redirect != null) return redirect;
        context.apply(model, session, PAGE.section());
        Admin admin = new Admin();
        List<AdminRole> roles = service.getAvailableRoles();
        Integer selectedRoleId = resolveDefaultRoleId(roles);
        admin.setRoleId(selectedRoleId);
        model.addAttribute("roles", roles);
        model.addAttribute("selectedRoleId", selectedRoleId);
        return PAGE.form(model, admin, null);
    }

    @PostMapping
    public String createAdmin(Admin admin,
                              @RequestParam("roleId") Integer roleId,
                              HttpSession session,
                              RedirectAttributes flash) {
        String redirect = context.guardAccess(session, AdminService.ROLE_SUPER_ADMIN);
        if (redirect != null) return redirect;
        admin.setRoleId(roleId);
        if (!service.createAdmin(admin)) {
            return PAGE.error(flash, "新增管理员失败");
        }
        if (!service.updateAdminRole(admin.getId(), roleId)) {
            return PAGE.error(flash, "管理员权限设置失败");
        }
        flash.addFlashAttribute("successMessage", "新增管理员成功");
        return "redirect:/admin/admins";
    }

    @GetMapping("/{id}/edit")
    public String editAdmin(@PathVariable("id") Integer id, Model model, HttpSession session, RedirectAttributes flash) {
        String redirect = context.guardAccess(session, AdminService.ROLE_SUPER_ADMIN);
        if (redirect != null) return redirect;
        Admin admin = service.getAdmin(id);
        if (admin == null) {
            return PAGE.missing(flash);
        }
        admin.setPassword("");
        context.apply(model, session, PAGE.section());
        List<AdminRole> roles = service.getAvailableRoles();
        Integer selectedRoleId = service.getPrimaryRoleId(id);
        Integer resolvedRoleId = selectedRoleId == null ? resolveDefaultRoleId(roles) : selectedRoleId;
        admin.setRoleId(resolvedRoleId);
        model.addAttribute("roles", roles);
        model.addAttribute("selectedRoleId", resolvedRoleId);
        return PAGE.form(model, admin, id);
    }

    @PostMapping("/{id}")
    public String updateAdmin(@PathVariable("id") Integer id,
                              Admin admin,
                              @RequestParam("roleId") Integer roleId,
                              HttpSession session,
                              RedirectAttributes flash) {
        String redirect = context.guardAccess(session, AdminService.ROLE_SUPER_ADMIN);
        if (redirect != null) return redirect;
        admin.setId(id);
        if (!service.updateAdmin(admin)) {
            return PAGE.error(flash, "更新管理员失败");
        }
        if (!service.updateAdminRole(admin.getId(), roleId)) {
            return PAGE.error(flash, "管理员权限更新失败");
        }
        flash.addFlashAttribute("successMessage", "更新管理员成功");
        return "redirect:/admin/admins";
    }

    @PostMapping("/{id}/delete")
    public String deleteAdmin(@PathVariable("id") Integer id, HttpSession session, RedirectAttributes flash) {
        String redirect = context.guardAccess(session, AdminService.ROLE_SUPER_ADMIN);
        if (redirect != null) return redirect;
        return PAGE.result(flash, "删除", service.deleteAdmin(id));
    }

    private Integer resolveDefaultRoleId(List<AdminRole> roles) {
        if (roles == null || roles.isEmpty()) {
            return null;
        }
        for (AdminRole role : roles) {
            if (AdminService.ROLE_SUPER_ADMIN.equals(role.getName())
                    || AdminService.ROLE_LEGACY_SYSTEM_ADMIN.equals(role.getName())) {
                return role.getId();
            }
        }
        return roles.get(0).getId();
    }
}
