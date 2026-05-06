package top.movie.recommendation.adminmoduel.controller;

import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import top.movie.recommendation.adminmoduel.dto.AdminOverviewResponse;
import top.movie.recommendation.adminmoduel.dto.OverviewChartItem;
import top.movie.recommendation.adminmoduel.entity.Actor;
import top.movie.recommendation.adminmoduel.entity.Admin;
import top.movie.recommendation.adminmoduel.entity.AdminRole;
import top.movie.recommendation.adminmoduel.entity.AnimeCharacter;
import top.movie.recommendation.adminmoduel.entity.Movie;
import top.movie.recommendation.adminmoduel.entity.User;
import top.movie.recommendation.adminmoduel.service.AdminCommunityService;
import top.movie.recommendation.adminmoduel.service.AdminActorService;
import top.movie.recommendation.adminmoduel.service.AdminAnimeCharacterService;
import top.movie.recommendation.adminmoduel.service.AdminMovieService;
import top.movie.recommendation.adminmoduel.service.AdminOverviewService;
import top.movie.recommendation.adminmoduel.service.AdminService;
import top.movie.recommendation.adminmoduel.service.AdminUserService;

import java.util.List;

@Controller
@RequestMapping("/admin")
public class AdminPageController {
    private final AdminService adminService;
    private final AdminOverviewService adminOverviewService;
    private final AdminMovieService adminMovieService;
    private final AdminUserService adminUserService;
    private final AdminActorService adminActorService;
    private final AdminAnimeCharacterService adminAnimeCharacterService;
    private final AdminCommunityService adminCommunityService;

    public AdminPageController(AdminService adminService,
                               AdminOverviewService adminOverviewService,
                               AdminMovieService adminMovieService,
                               AdminUserService adminUserService,
                               AdminActorService adminActorService,
                               AdminAnimeCharacterService adminAnimeCharacterService,
                               AdminCommunityService adminCommunityService) {
        this.adminService = adminService;
        this.adminOverviewService = adminOverviewService;
        this.adminMovieService = adminMovieService;
        this.adminUserService = adminUserService;
        this.adminActorService = adminActorService;
        this.adminAnimeCharacterService = adminAnimeCharacterService;
        this.adminCommunityService = adminCommunityService;
    }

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
        String redirect = guardAccess(session);
        if (redirect != null) {
            return redirect;
        }
        applyAdminContext(model, session, "overview");
        AdminOverviewResponse overview = adminOverviewService.getOverview();
        model.addAttribute("overview", overview);
        model.addAttribute("movieTypeMax", getMaxValue(overview.getMovieTypeDistribution()));
        model.addAttribute("registrationMax", getMaxValue(overview.getUserRegistrations()));
        return "admin/overview";
    }

    @GetMapping("/movies")
    public String movies(Model model, HttpSession session) {
        String redirect = guardAccess(session, AdminService.ROLE_CONTENT_ADMIN);
        if (redirect != null) {
            return redirect;
        }
        applyAdminContext(model, session, "movies");
        model.addAttribute("movies", adminMovieService.getMovies());
        return "admin/movies";
    }

    @GetMapping("/movies/new")
    public String newMovie(Model model, HttpSession session) {
        String redirect = guardAccess(session, AdminService.ROLE_CONTENT_ADMIN);
        if (redirect != null) {
            return redirect;
        }
        applyAdminContext(model, session, "movies");
        model.addAttribute("movie", new Movie());
        model.addAttribute("formTitle", "新增影视");
        model.addAttribute("formAction", "/admin/movies");
        return "admin/movie-form";
    }

    @PostMapping("/movies")
    public String createMovie(Movie movie, HttpSession session, RedirectAttributes redirectAttributes) {
        String redirect = guardAccess(session, AdminService.ROLE_CONTENT_ADMIN);
        if (redirect != null) {
            return redirect;
        }
        if (!adminMovieService.createMovie(movie)) {
            redirectAttributes.addFlashAttribute("errorMessage", "新增影视失败");
            return "redirect:/admin/movies";
        }
        redirectAttributes.addFlashAttribute("successMessage", "新增影视成功");
        return "redirect:/admin/movies";
    }

    @GetMapping("/movies/{id}/edit")
    public String editMovie(@PathVariable("id") Integer id, Model model, HttpSession session, RedirectAttributes redirectAttributes) {
        String redirect = guardAccess(session, AdminService.ROLE_CONTENT_ADMIN);
        if (redirect != null) {
            return redirect;
        }
        Movie movie = adminMovieService.getMovie(id);
        if (movie == null) {
            redirectAttributes.addFlashAttribute("errorMessage", "未找到对应影视");
            return "redirect:/admin/movies";
        }
        applyAdminContext(model, session, "movies");
        model.addAttribute("movie", movie);
        model.addAttribute("formTitle", "编辑影视");
        model.addAttribute("formAction", "/admin/movies/" + id);
        return "admin/movie-form";
    }

    @PostMapping("/movies/{id}")
    public String updateMovie(@PathVariable("id") Integer id, Movie movie, HttpSession session, RedirectAttributes redirectAttributes) {
        String redirect = guardAccess(session, AdminService.ROLE_CONTENT_ADMIN);
        if (redirect != null) {
            return redirect;
        }
        movie.setId(id);
        if (!adminMovieService.updateMovie(movie)) {
            redirectAttributes.addFlashAttribute("errorMessage", "更新影视失败");
            return "redirect:/admin/movies";
        }
        redirectAttributes.addFlashAttribute("successMessage", "更新影视成功");
        return "redirect:/admin/movies";
    }

    @PostMapping("/movies/{id}/delete")
    public String deleteMovie(@PathVariable("id") Integer id, HttpSession session, RedirectAttributes redirectAttributes) {
        String redirect = guardAccess(session, AdminService.ROLE_CONTENT_ADMIN);
        if (redirect != null) {
            return redirect;
        }
        if (!adminMovieService.deleteMovie(id)) {
            redirectAttributes.addFlashAttribute("errorMessage", "删除影视失败");
            return "redirect:/admin/movies";
        }
        redirectAttributes.addFlashAttribute("successMessage", "删除影视成功");
        return "redirect:/admin/movies";
    }

    @GetMapping("/users")
    public String users(Model model, HttpSession session) {
        String redirect = guardAccess(session, AdminService.ROLE_USER_ADMIN);
        if (redirect != null) {
            return redirect;
        }
        applyAdminContext(model, session, "users");
        model.addAttribute("users", adminUserService.getUsers());
        return "admin/users";
    }

    @GetMapping("/users/new")
    public String newUser(Model model, HttpSession session) {
        String redirect = guardAccess(session, AdminService.ROLE_USER_ADMIN);
        if (redirect != null) {
            return redirect;
        }
        applyAdminContext(model, session, "users");
        model.addAttribute("user", new User());
        model.addAttribute("formTitle", "新增用户");
        model.addAttribute("formAction", "/admin/users");
        return "admin/user-form";
    }

    @PostMapping("/users")
    public String createUser(User user, HttpSession session, RedirectAttributes redirectAttributes) {
        String redirect = guardAccess(session, AdminService.ROLE_USER_ADMIN);
        if (redirect != null) {
            return redirect;
        }
        if (!adminUserService.createUser(user)) {
            redirectAttributes.addFlashAttribute("errorMessage", "新增用户失败");
            return "redirect:/admin/users";
        }
        redirectAttributes.addFlashAttribute("successMessage", "新增用户成功");
        return "redirect:/admin/users";
    }

    @GetMapping("/users/{id}/edit")
    public String editUser(@PathVariable("id") Integer id, Model model, HttpSession session, RedirectAttributes redirectAttributes) {
        String redirect = guardAccess(session, AdminService.ROLE_USER_ADMIN);
        if (redirect != null) {
            return redirect;
        }
        User user = adminUserService.getUser(id);
        if (user == null) {
            redirectAttributes.addFlashAttribute("errorMessage", "未找到对应用户");
            return "redirect:/admin/users";
        }
        user.setPassword("");
        applyAdminContext(model, session, "users");
        model.addAttribute("user", user);
        model.addAttribute("formTitle", "编辑用户");
        model.addAttribute("formAction", "/admin/users/" + id);
        return "admin/user-form";
    }

    @PostMapping("/users/{id}")
    public String updateUser(@PathVariable("id") Integer id, User user, HttpSession session, RedirectAttributes redirectAttributes) {
        String redirect = guardAccess(session, AdminService.ROLE_USER_ADMIN);
        if (redirect != null) {
            return redirect;
        }
        user.setId(id);
        if (!adminUserService.updateUser(user)) {
            redirectAttributes.addFlashAttribute("errorMessage", "更新用户失败");
            return "redirect:/admin/users";
        }
        redirectAttributes.addFlashAttribute("successMessage", "更新用户成功");
        return "redirect:/admin/users";
    }

    @PostMapping("/users/{id}/delete")
    public String deleteUser(@PathVariable("id") Integer id, HttpSession session, RedirectAttributes redirectAttributes) {
        String redirect = guardAccess(session, AdminService.ROLE_USER_ADMIN);
        if (redirect != null) {
            return redirect;
        }
        if (!adminUserService.deleteUser(id)) {
            redirectAttributes.addFlashAttribute("errorMessage", "删除用户失败");
            return "redirect:/admin/users";
        }
        redirectAttributes.addFlashAttribute("successMessage", "删除用户成功");
        return "redirect:/admin/users";
    }

    @GetMapping("/actors")
    public String actors(Model model, HttpSession session) {
        String redirect = guardAccess(session, AdminService.ROLE_CONTENT_ADMIN);
        if (redirect != null) {
            return redirect;
        }
        applyAdminContext(model, session, "actors");
        model.addAttribute("actors", adminActorService.getActors());
        return "admin/actors";
    }

    @GetMapping("/actors/new")
    public String newActor(Model model, HttpSession session) {
        String redirect = guardAccess(session, AdminService.ROLE_CONTENT_ADMIN);
        if (redirect != null) {
            return redirect;
        }
        applyAdminContext(model, session, "actors");
        model.addAttribute("actor", new Actor());
        model.addAttribute("formTitle", "新增演员");
        model.addAttribute("formAction", "/admin/actors");
        return "admin/actor-form";
    }

    @PostMapping("/actors")
    public String createActor(Actor actor, HttpSession session, RedirectAttributes redirectAttributes) {
        String redirect = guardAccess(session, AdminService.ROLE_CONTENT_ADMIN);
        if (redirect != null) {
            return redirect;
        }
        if (!adminActorService.createActor(actor)) {
            redirectAttributes.addFlashAttribute("errorMessage", "新增演员失败");
            return "redirect:/admin/actors";
        }
        redirectAttributes.addFlashAttribute("successMessage", "新增演员成功");
        return "redirect:/admin/actors";
    }

    @GetMapping("/actors/{id}/edit")
    public String editActor(@PathVariable("id") Integer id, Model model, HttpSession session, RedirectAttributes redirectAttributes) {
        String redirect = guardAccess(session, AdminService.ROLE_CONTENT_ADMIN);
        if (redirect != null) {
            return redirect;
        }
        Actor actor = adminActorService.getActor(id);
        if (actor == null) {
            redirectAttributes.addFlashAttribute("errorMessage", "未找到对应演员");
            return "redirect:/admin/actors";
        }
        applyAdminContext(model, session, "actors");
        model.addAttribute("actor", actor);
        model.addAttribute("formTitle", "编辑演员");
        model.addAttribute("formAction", "/admin/actors/" + id);
        return "admin/actor-form";
    }

    @PostMapping("/actors/{id}")
    public String updateActor(@PathVariable("id") Integer id, Actor actor, HttpSession session, RedirectAttributes redirectAttributes) {
        String redirect = guardAccess(session, AdminService.ROLE_CONTENT_ADMIN);
        if (redirect != null) {
            return redirect;
        }
        actor.setId(id);
        if (!adminActorService.updateActor(actor)) {
            redirectAttributes.addFlashAttribute("errorMessage", "更新演员失败");
            return "redirect:/admin/actors";
        }
        redirectAttributes.addFlashAttribute("successMessage", "更新演员成功");
        return "redirect:/admin/actors";
    }

    @PostMapping("/actors/{id}/delete")
    public String deleteActor(@PathVariable("id") Integer id, HttpSession session, RedirectAttributes redirectAttributes) {
        String redirect = guardAccess(session, AdminService.ROLE_CONTENT_ADMIN);
        if (redirect != null) {
            return redirect;
        }
        if (!adminActorService.deleteActor(id)) {
            redirectAttributes.addFlashAttribute("errorMessage", "删除演员失败");
            return "redirect:/admin/actors";
        }
        redirectAttributes.addFlashAttribute("successMessage", "删除演员成功");
        return "redirect:/admin/actors";
    }

    @GetMapping("/characters")
    public String characters(Model model, HttpSession session) {
        String redirect = guardAccess(session, AdminService.ROLE_CONTENT_ADMIN);
        if (redirect != null) {
            return redirect;
        }
        applyAdminContext(model, session, "characters");
        model.addAttribute("characters", adminAnimeCharacterService.getCharacters());
        return "admin/characters";
    }

    @GetMapping("/characters/new")
    public String newCharacter(Model model, HttpSession session) {
        String redirect = guardAccess(session, AdminService.ROLE_CONTENT_ADMIN);
        if (redirect != null) {
            return redirect;
        }
        applyAdminContext(model, session, "characters");
        model.addAttribute("character", new AnimeCharacter());
        model.addAttribute("formTitle", "新增角色");
        model.addAttribute("formAction", "/admin/characters");
        return "admin/character-form";
    }

    @PostMapping("/characters")
    public String createCharacter(AnimeCharacter character, HttpSession session, RedirectAttributes redirectAttributes) {
        String redirect = guardAccess(session, AdminService.ROLE_CONTENT_ADMIN);
        if (redirect != null) {
            return redirect;
        }
        if (!adminAnimeCharacterService.createCharacter(character)) {
            redirectAttributes.addFlashAttribute("errorMessage", "新增角色失败");
            return "redirect:/admin/characters";
        }
        redirectAttributes.addFlashAttribute("successMessage", "新增角色成功");
        return "redirect:/admin/characters";
    }

    @GetMapping("/characters/{id}/edit")
    public String editCharacter(@PathVariable("id") Integer id, Model model, HttpSession session, RedirectAttributes redirectAttributes) {
        String redirect = guardAccess(session, AdminService.ROLE_CONTENT_ADMIN);
        if (redirect != null) {
            return redirect;
        }
        AnimeCharacter character = adminAnimeCharacterService.getCharacter(id);
        if (character == null) {
            redirectAttributes.addFlashAttribute("errorMessage", "未找到对应角色");
            return "redirect:/admin/characters";
        }
        applyAdminContext(model, session, "characters");
        model.addAttribute("character", character);
        model.addAttribute("formTitle", "编辑角色");
        model.addAttribute("formAction", "/admin/characters/" + id);
        return "admin/character-form";
    }

    @PostMapping("/characters/{id}")
    public String updateCharacter(@PathVariable("id") Integer id, AnimeCharacter character, HttpSession session, RedirectAttributes redirectAttributes) {
        String redirect = guardAccess(session, AdminService.ROLE_CONTENT_ADMIN);
        if (redirect != null) {
            return redirect;
        }
        character.setId(id);
        if (!adminAnimeCharacterService.updateCharacter(character)) {
            redirectAttributes.addFlashAttribute("errorMessage", "更新角色失败");
            return "redirect:/admin/characters";
        }
        redirectAttributes.addFlashAttribute("successMessage", "更新角色成功");
        return "redirect:/admin/characters";
    }

    @PostMapping("/characters/{id}/delete")
    public String deleteCharacter(@PathVariable("id") Integer id, HttpSession session, RedirectAttributes redirectAttributes) {
        String redirect = guardAccess(session, AdminService.ROLE_CONTENT_ADMIN);
        if (redirect != null) {
            return redirect;
        }
        if (!adminAnimeCharacterService.deleteCharacter(id)) {
            redirectAttributes.addFlashAttribute("errorMessage", "删除角色失败");
            return "redirect:/admin/characters";
        }
        redirectAttributes.addFlashAttribute("successMessage", "删除角色成功");
        return "redirect:/admin/characters";
    }

    @GetMapping("/ratings")
    public String ratings(Model model, HttpSession session) {
        String redirect = guardAccess(session, AdminService.ROLE_COMMUNITY_ADMIN);
        if (redirect != null) {
            return redirect;
        }
        applyAdminContext(model, session, "ratings");
        model.addAttribute("movieRatings", adminCommunityService.getMovieRatings());
        model.addAttribute("actorRatings", adminCommunityService.getActorRatings());
        model.addAttribute("characterRatings", adminCommunityService.getAnimeCharacterRatings());
        return "admin/ratings";
    }

    @PostMapping("/ratings/movies/{userId}/{movieId}")
    public String updateMovieRating(@PathVariable("userId") Integer userId,
                                    @PathVariable("movieId") Integer movieId,
                                    @RequestParam("blocked") boolean blocked,
                                    HttpSession session,
                                    RedirectAttributes redirectAttributes) {
        String redirect = guardAccess(session, AdminService.ROLE_COMMUNITY_ADMIN);
        if (redirect != null) {
            return redirect;
        }
        if (!adminCommunityService.updateMovieRatingBlocked(userId, movieId, blocked)) {
            redirectAttributes.addFlashAttribute("errorMessage", "更新影视评分状态失败");
            return "redirect:/admin/ratings";
        }
        redirectAttributes.addFlashAttribute("successMessage", "更新影视评分状态成功");
        return "redirect:/admin/ratings";
    }

    @PostMapping("/ratings/actors/{userId}/{actorId}")
    public String updateActorRating(@PathVariable("userId") Integer userId,
                                    @PathVariable("actorId") Integer actorId,
                                    @RequestParam("blocked") boolean blocked,
                                    HttpSession session,
                                    RedirectAttributes redirectAttributes) {
        String redirect = guardAccess(session, AdminService.ROLE_COMMUNITY_ADMIN);
        if (redirect != null) {
            return redirect;
        }
        if (!adminCommunityService.updateActorRatingBlocked(userId, actorId, blocked)) {
            redirectAttributes.addFlashAttribute("errorMessage", "更新演员评分状态失败");
            return "redirect:/admin/ratings";
        }
        redirectAttributes.addFlashAttribute("successMessage", "更新演员评分状态成功");
        return "redirect:/admin/ratings";
    }

    @PostMapping("/ratings/characters/{userId}/{characterId}")
    public String updateCharacterRating(@PathVariable("userId") Integer userId,
                                        @PathVariable("characterId") Integer characterId,
                                        @RequestParam("blocked") boolean blocked,
                                        HttpSession session,
                                        RedirectAttributes redirectAttributes) {
        String redirect = guardAccess(session, AdminService.ROLE_COMMUNITY_ADMIN);
        if (redirect != null) {
            return redirect;
        }
        if (!adminCommunityService.updateAnimeCharacterRatingBlocked(userId, characterId, blocked)) {
            redirectAttributes.addFlashAttribute("errorMessage", "更新角色评分状态失败");
            return "redirect:/admin/ratings";
        }
        redirectAttributes.addFlashAttribute("successMessage", "更新角色评分状态成功");
        return "redirect:/admin/ratings";
    }

    @GetMapping("/admins")
    public String admins(Model model, HttpSession session) {
        String redirect = guardAccess(session, AdminService.ROLE_SUPER_ADMIN);
        if (redirect != null) {
            return redirect;
        }
        applyAdminContext(model, session, "admins");
        List<Admin> admins = adminService.getAdmins();
        model.addAttribute("admins", admins);
        model.addAttribute("adminRoleMap", adminService.getAdminRoleNameMap(admins));
        return "admin/admins";
    }

    @GetMapping("/admins/new")
    public String newAdmin(Model model, HttpSession session) {
        String redirect = guardAccess(session, AdminService.ROLE_SUPER_ADMIN);
        if (redirect != null) {
            return redirect;
        }
        applyAdminContext(model, session, "admins");
        Admin admin = new Admin();
        List<AdminRole> roles = adminService.getAvailableRoles();
        Integer selectedRoleId = resolveDefaultRoleId(roles);
        admin.setRoleId(selectedRoleId);
        model.addAttribute("admin", admin);
        model.addAttribute("roles", roles);
        model.addAttribute("selectedRoleId", selectedRoleId);
        model.addAttribute("formTitle", "新增管理员");
        model.addAttribute("formAction", "/admin/admins");
        return "admin/admin-form";
    }

    @PostMapping("/admins")
    public String createAdmin(Admin admin,
                              @RequestParam("roleId") Integer roleId,
                              HttpSession session,
                              RedirectAttributes redirectAttributes) {
        String redirect = guardAccess(session, AdminService.ROLE_SUPER_ADMIN);
        if (redirect != null) {
            return redirect;
        }
        admin.setRoleId(roleId);
        if (!adminService.createAdmin(admin)) {
            redirectAttributes.addFlashAttribute("errorMessage", "新增管理员失败");
            return "redirect:/admin/admins";
        }
        if (!adminService.updateAdminRole(admin.getId(), roleId)) {
            redirectAttributes.addFlashAttribute("errorMessage", "管理员权限设置失败");
            return "redirect:/admin/admins";
        }
        redirectAttributes.addFlashAttribute("successMessage", "新增管理员成功");
        return "redirect:/admin/admins";
    }

    @GetMapping("/admins/{id}/edit")
    public String editAdmin(@PathVariable("id") Integer id, Model model, HttpSession session, RedirectAttributes redirectAttributes) {
        String redirect = guardAccess(session, AdminService.ROLE_SUPER_ADMIN);
        if (redirect != null) {
            return redirect;
        }
        Admin admin = adminService.getAdmin(id);
        if (admin == null) {
            redirectAttributes.addFlashAttribute("errorMessage", "未找到对应管理员");
            return "redirect:/admin/admins";
        }
        admin.setPassword("");
        applyAdminContext(model, session, "admins");
        List<AdminRole> roles = adminService.getAvailableRoles();
        Integer selectedRoleId = adminService.getPrimaryRoleId(id);
        Integer resolvedRoleId = selectedRoleId == null ? resolveDefaultRoleId(roles) : selectedRoleId;
        admin.setRoleId(resolvedRoleId);
        model.addAttribute("admin", admin);
        model.addAttribute("roles", roles);
        model.addAttribute("selectedRoleId", resolvedRoleId);
        model.addAttribute("formTitle", "编辑管理员");
        model.addAttribute("formAction", "/admin/admins/" + id);
        return "admin/admin-form";
    }

    @PostMapping("/admins/{id}")
    public String updateAdmin(@PathVariable("id") Integer id,
                              Admin admin,
                              @RequestParam("roleId") Integer roleId,
                              HttpSession session,
                              RedirectAttributes redirectAttributes) {
        String redirect = guardAccess(session, AdminService.ROLE_SUPER_ADMIN);
        if (redirect != null) {
            return redirect;
        }
        admin.setId(id);
        if (!adminService.updateAdmin(admin)) {
            redirectAttributes.addFlashAttribute("errorMessage", "更新管理员失败");
            return "redirect:/admin/admins";
        }
        if (!adminService.updateAdminRole(admin.getId(), roleId)) {
            redirectAttributes.addFlashAttribute("errorMessage", "管理员权限更新失败");
            return "redirect:/admin/admins";
        }
        redirectAttributes.addFlashAttribute("successMessage", "更新管理员成功");
        return "redirect:/admin/admins";
    }

    @PostMapping("/admins/{id}/delete")
    public String deleteAdmin(@PathVariable("id") Integer id, HttpSession session, RedirectAttributes redirectAttributes) {
        String redirect = guardAccess(session, AdminService.ROLE_SUPER_ADMIN);
        if (redirect != null) {
            return redirect;
        }
        if (!adminService.deleteAdmin(id)) {
            redirectAttributes.addFlashAttribute("errorMessage", "删除管理员失败");
            return "redirect:/admin/admins";
        }
        redirectAttributes.addFlashAttribute("successMessage", "删除管理员成功");
        return "redirect:/admin/admins";
    }

    private void applyAdminContext(Model model, HttpSession session, String activeNav) {
        Object username = session.getAttribute("adminUsername");
        model.addAttribute("adminUsername", username == null ? "管理员" : username.toString());
        model.addAttribute("activeNav", activeNav);
        Integer adminId = getAdminId(session);
        model.addAttribute("adminRoles", adminService.getRoleNamesByAdminId(adminId));
    }

    private Integer getAdminId(HttpSession session) {
        Object adminId = session.getAttribute("adminId");
        if (adminId instanceof Integer id) {
            return id;
        }
        return null;
    }

    private String guardAccess(HttpSession session, String... requiredRoles) {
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
