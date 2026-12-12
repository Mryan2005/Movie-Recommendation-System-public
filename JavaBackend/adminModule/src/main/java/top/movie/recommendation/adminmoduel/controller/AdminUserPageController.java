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
import top.movie.recommendation.adminmoduel.entity.User;
import top.movie.recommendation.adminmoduel.service.AdminService;
import top.movie.recommendation.adminmoduel.service.AdminUserService;

import java.util.List;

@Controller
@RequestMapping("/admin/users")
@RequiredArgsConstructor
public class AdminUserPageController {
    private static final AdminCrudPage PAGE = new AdminCrudPage("users", "user", "用户");

    private final AdminPageContext context;
    private final AdminUserService service;

    @GetMapping
    public String users(@RequestParam(value = "page", defaultValue = "1") int page,
                        @RequestParam(value = "size", defaultValue = "20") int size,
                        @RequestParam(value = "keyword", required = false) String keyword,
                        Model model, HttpSession session) {
        String redirect = context.guardAccess(session, AdminService.ROLE_USER_ADMIN);
        if (redirect != null) return redirect;
        context.apply(model, session, PAGE.section());
        String query = AdminCrudPage.searchTerm(keyword);
        List<User> items = query == null
                ? service.getUsers(page, size)
                : service.searchUsers(query, page, size);
        int total = query == null ? service.getTotalCount() : service.getSearchCount(query);
        return PAGE.list(model, items, query, page, size, total);
    }

    @PostMapping("/batch-delete")
    public String batchDeleteUsers(@RequestParam("ids") List<Integer> ids, HttpSession session,
                                   RedirectAttributes flash) {
        String redirect = context.guardAccess(session, AdminService.ROLE_USER_ADMIN);
        if (redirect != null) return redirect;
        return PAGE.batchDelete(flash, ids, service::deleteUsers);
    }

    @GetMapping("/new")
    public String newUser(Model model, HttpSession session) {
        String redirect = context.guardAccess(session, AdminService.ROLE_USER_ADMIN);
        if (redirect != null) return redirect;
        context.apply(model, session, PAGE.section());
        return PAGE.form(model, new User(), null);
    }

    @PostMapping
    public String createUser(User user, HttpSession session, RedirectAttributes flash) {
        String redirect = context.guardAccess(session, AdminService.ROLE_USER_ADMIN);
        if (redirect != null) return redirect;
        return PAGE.result(flash, "新增", service.createUser(user));
    }

    @GetMapping("/{id}/edit")
    public String editUser(@PathVariable("id") Integer id, Model model, HttpSession session,
                           RedirectAttributes flash) {
        String redirect = context.guardAccess(session, AdminService.ROLE_USER_ADMIN);
        if (redirect != null) return redirect;
        User user = service.getUser(id);
        if (user == null) return PAGE.missing(flash);
        user.setPassword("");
        context.apply(model, session, PAGE.section());
        return PAGE.form(model, user, id);
    }

    @PostMapping("/{id}")
    public String updateUser(@PathVariable("id") Integer id, User user, HttpSession session,
                             RedirectAttributes flash) {
        String redirect = context.guardAccess(session, AdminService.ROLE_USER_ADMIN);
        if (redirect != null) return redirect;
        user.setId(id);
        return PAGE.result(flash, "更新", service.updateUser(user));
    }

    @PostMapping("/{id}/delete")
    public String deleteUser(@PathVariable("id") Integer id, HttpSession session, RedirectAttributes flash) {
        String redirect = context.guardAccess(session, AdminService.ROLE_USER_ADMIN);
        if (redirect != null) return redirect;
        return PAGE.result(flash, "删除", service.deleteUser(id));
    }
}
