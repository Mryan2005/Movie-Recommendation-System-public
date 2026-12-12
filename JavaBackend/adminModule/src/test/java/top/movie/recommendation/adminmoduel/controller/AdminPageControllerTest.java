package top.movie.recommendation.adminmoduel.controller;

import com.opencsv.exceptions.CsvValidationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;
import org.springframework.web.servlet.view.InternalResourceViewResolver;
import top.movie.recommendation.adminmoduel.entity.Admin;
import top.movie.recommendation.adminmoduel.entity.AdminRole;
import top.movie.recommendation.adminmoduel.entity.Movie;
import top.movie.recommendation.adminmoduel.entity.User;
import top.movie.recommendation.adminmoduel.service.AdminActorService;
import top.movie.recommendation.adminmoduel.service.AdminAnimeCharacterService;
import top.movie.recommendation.adminmoduel.service.AdminCommunityService;
import top.movie.recommendation.adminmoduel.service.AdminFeedbackService;
import top.movie.recommendation.adminmoduel.service.AdminMovieService;
import top.movie.recommendation.adminmoduel.service.AdminOverviewService;
import top.movie.recommendation.adminmoduel.service.AdminService;
import top.movie.recommendation.adminmoduel.service.AdminUserService;

import java.io.IOException;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@ExtendWith(MockitoExtension.class)
class AdminPageControllerTest {
    @Mock private AdminService admins;
    @Mock private AdminOverviewService overview;
    @Mock private AdminMovieService movies;
    @Mock private AdminUserService users;
    @Mock private AdminActorService actors;
    @Mock private AdminAnimeCharacterService characters;
    @Mock private AdminCommunityService community;
    @Mock private AdminFeedbackService feedback;
    private final MockHttpSession session = new MockHttpSession();
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        session.setAttribute("adminId", 7);
        AdminPageContext context = new AdminPageContext(admins);
        mvc = MockMvcBuilders.standaloneSetup(
                        new AdminPageController(admins, overview, context),
                        new AdminMoviePageController(context, movies),
                        new AdminUserPageController(context, users),
                        new AdminActorPageController(context, actors),
                        new AdminCharacterPageController(context, characters),
                        new AdminAccountPageController(context, admins),
                        new AdminCommunityPageController(context, community),
                        new AdminFeedbackPageController(context, feedback))
                .setViewResolvers(new InternalResourceViewResolver("/templates/", ".html"))
                .build();
    }

    @Test
    void pageRoutesMatchTheExistingTemplates() {
        Set<String> expected = new HashSet<>(List.of(
                "GET /login", "POST /login", "POST /logout", "GET /overview",
                "GET /feedback", "POST /feedback/{id}/resolve",
                "GET /ratings", "POST /ratings/batch-block",
                "POST /comments/{id}/block", "POST /comments/{id}/delete", "POST /comments/batch-delete"));
        for (String entity : List.of("movie", "actor", "character", "user", "admin")) {
            String base = "/" + entity + "s";
            expected.add("GET " + base);
            expected.add("GET " + base + "/new");
            expected.add("GET " + base + "/{id}/edit");
            expected.add("POST " + base);
            expected.add("POST " + base + "/{id}");
            expected.add("POST " + base + "/{id}/delete");
            expected.add("POST " + base + "/batch-delete");
        }
        for (String entity : List.of("movie", "actor", "character")) {
            expected.add("GET /" + entity + "-reviews");
            expected.add("POST /" + entity + "s/import");
            String rating = "POST /ratings/" + entity + "s/{userId}/{" + entity + "Id}";
            expected.add(rating);
            expected.add(rating + "/delete");
        }
        var mappings = mvc.getDispatcherServlet().getWebApplicationContext()
                .getBean(RequestMappingHandlerMapping.class);
        Set<String> routes = new HashSet<>();
        for (var mapping : mappings.getHandlerMethods().keySet()) {
            for (String path : mapping.getPatternValues()) {
                assertThat(path).startsWith("/admin/");
                for (var method : mapping.getMethodsCondition().getMethods()) {
                    routes.add(method + " " + path.replaceFirst("^/admin/", "/"));
                }
            }
        }
        assertThat(routes).containsExactlyInAnyOrderElementsOf(expected);
    }

    @Test
    void loginAndLogoutMaintainSessionAttributes() throws Exception {
        Admin admin = new Admin();
        admin.setId(12);
        admin.setUsername("editor");
        when(admins.authenticate("editor", "example")).thenReturn(admin);
        mvc.perform(post("/admin/login").session(session).param("username", "editor").param("password", "example"))
                .andExpect(view().name("redirect:/admin/overview"));
        assertThat(session.getAttribute("adminId")).isEqualTo(12);
        assertThat(session.getAttribute("adminUsername")).isEqualTo("editor");
        mvc.perform(post("/admin/logout").session(session)).andExpect(view().name("redirect:/admin/login"));
        assertThat(session.isInvalid()).isTrue();
    }

    @Test
    void invalidSessionOrMissingRoleNeverCallsBusinessServices() throws Exception {
        mvc.perform(get("/admin/overview")).andExpect(view().name("redirect:/admin/login"));
        mvc.perform(post("/admin/movies/5/delete").session(session))
                .andExpect(view().name("redirect:/admin/login?error=权限不足"));
        mvc.perform(post("/admin/ratings/actors/2/3/delete").session(session))
                .andExpect(view().name("redirect:/admin/login?error=权限不足"));
        verify(admins).hasAnyRole(7, AdminService.ROLE_CONTENT_ADMIN);
        verify(admins).hasAnyRole(7, AdminService.ROLE_SUPER_ADMIN);
        verifyNoInteractions(overview, movies, community);
    }

    @Test
    void movieSearchTrimsKeywordAndReportsPagination() throws Exception {
        when(admins.hasAnyRole(7, AdminService.ROLE_CONTENT_ADMIN)).thenReturn(true);
        List<Movie> results = List.of(new Movie());
        when(movies.searchMovies("Film", 2, 3)).thenReturn(results);
        when(movies.getSearchCount("Film")).thenReturn(7);
        mvc.perform(get("/admin/movies").session(session).param("keyword", " Film ")
                        .param("page", "2").param("size", "3"))
                .andExpect(view().name("admin/movies"))
                .andExpect(model().attribute("movies", results))
                .andExpect(model().attribute("keyword", "Film"))
                .andExpect(model().attribute("currentPage", 2))
                .andExpect(model().attribute("pageSize", 3))
                .andExpect(model().attribute("totalPages", 3))
                .andExpect(model().attribute("activeNav", "movies"))
                .andExpect(model().attribute("adminUsername", "管理员"));
    }

    @Test
    void userEditClearsPasswordAndUsesPathId() throws Exception {
        when(admins.hasAnyRole(7, AdminService.ROLE_USER_ADMIN)).thenReturn(true);
        User user = new User();
        user.setPassword("stored-hash");
        when(users.getUser(17)).thenReturn(user);
        mvc.perform(get("/admin/users/17/edit").session(session))
                .andExpect(view().name("admin/user-form"))
                .andExpect(model().attribute("formAction", "/admin/users/17"))
                .andExpect(model().attribute("user", user));
        assertThat(user.getPassword()).isEmpty();
        mvc.perform(post("/admin/users/17").session(session).param("id", "3"))
                .andExpect(view().name("redirect:/admin/users"))
                .andExpect(flash().attribute("errorMessage", "更新用户失败"));
        verify(users).updateUser(argThat(edited -> edited.getId() == 17));
    }

    @Test
    void adminEditFallsBackToLegacySystemRole() throws Exception {
        when(admins.isSuperAdmin(7)).thenReturn(true);
        Admin admin = new Admin();
        admin.setPassword("stored-hash");
        when(admins.getAdmin(5)).thenReturn(admin);
        when(admins.getPrimaryRoleId(5)).thenReturn(null);
        AdminRole role = new AdminRole();
        role.setId(9);
        role.setName(AdminService.ROLE_LEGACY_SYSTEM_ADMIN);
        when(admins.getAvailableRoles()).thenReturn(List.of(new AdminRole(), role));
        mvc.perform(get("/admin/admins/5/edit").session(session))
                .andExpect(view().name("admin/admin-form"))
                .andExpect(model().attribute("selectedRoleId", 9));
        assertThat(admin.getPassword()).isEmpty();
        assertThat(admin.getRoleId()).isEqualTo(9);
    }

    @ParameterizedTest
    @ValueSource(strings = {"movies", "actors", "characters"})
    void csvExtensionIsCheckedBeforeImport(String path) throws Exception {
        when(admins.isSuperAdmin(7)).thenReturn(true);
        var file = new MockMultipartFile("file", "data.txt", "text/plain", new byte[]{1});
        mvc.perform(multipart("/admin/" + path + "/import").file(file).session(session))
                .andExpect(view().name("redirect:/admin/" + path))
                .andExpect(flash().attribute("errorMessage", "仅支持CSV文件"));
        verifyNoInteractions(movies, actors, characters);
    }

    @Test
    void csvImportKeepsRecordCountAndDistinctFailureMessages() throws Exception {
        when(admins.isSuperAdmin(7)).thenReturn(true);
        var file = new MockMultipartFile("file", "data.CSV", "text/csv", new byte[]{1});
        when(actors.importCsv(any())).thenReturn(3);
        when(movies.importCsv(any())).thenThrow(new IOException("io"));
        when(characters.importCsv(any())).thenThrow(new CsvValidationException("csv"));
        mvc.perform(multipart("/admin/actors/import").file(file).session(session))
                .andExpect(flash().attribute("successMessage", "成功导入 3 条演员记录"));
        mvc.perform(multipart("/admin/movies/import").file(file).session(session))
                .andExpect(flash().attribute("errorMessage", "文件读取失败: io"));
        mvc.perform(multipart("/admin/characters/import").file(file).session(session))
                .andExpect(flash().attribute("errorMessage", "CSV解析失败: csv"));
    }

    @Test
    void emptyReviewsStillShowOnePageAndRetainFalseFilter() throws Exception {
        when(admins.hasAnyRole(7, AdminService.ROLE_COMMUNITY_ADMIN)).thenReturn(true);
        mvc.perform(get("/admin/actor-reviews").session(session).param("blocked", "false"))
                .andExpect(view().name("admin/actor-reviews"))
                .andExpect(model().attribute("blocked", false))
                .andExpect(model().attribute("totalPages", 1));
        verify(community).searchActorRatings(null, null, null, false, 1, 20);
    }

    @Test
    void feedbackUsesSessionIdentityAndKeepsPendingRedirect() throws Exception {
        when(admins.hasAnyRole(7, AdminService.ROLE_CONTENT_ADMIN)).thenReturn(true);
        when(feedback.resolveFeedback(42, 7)).thenReturn(true);
        mvc.perform(post("/admin/feedback/42/resolve").session(session))
                .andExpect(view().name("redirect:/admin/feedback?tab=pending"))
                .andExpect(flash().attribute("successMessage", "已标记为已解决"));
    }

    @Test
    void catalogFormsBindConcreteTypesAndUsePathIds() throws Exception {
        when(admins.isSuperAdmin(7)).thenReturn(true);
        mvc.perform(post("/admin/movies").session(session).param("title", "Film"))
                .andExpect(view().name("redirect:/admin/movies"));
        verify(movies).createMovie(argThat(movie -> "Film".equals(movie.getTitle())));
        mvc.perform(post("/admin/actors/17").session(session).param("id", "4").param("name", "Actor"))
                .andExpect(view().name("redirect:/admin/actors"));
        verify(actors).updateActor(argThat(actor -> actor.getId() == 17 && "Actor".equals(actor.getName())));
        mvc.perform(post("/admin/characters/19").session(session).param("name", "Character"))
                .andExpect(view().name("redirect:/admin/characters"));
        verify(characters).updateCharacter(argThat(item -> item.getId() == 19 && "Character".equals(item.getName())));
    }

    @Test
    void catalogEditHandlesMissingItemsAndBatchDeletionUsesAffectedRows() throws Exception {
        when(admins.isSuperAdmin(7)).thenReturn(true);
        when(actors.deleteActors(List.of(2, 3))).thenReturn(1);
        mvc.perform(get("/admin/characters/8/edit").session(session))
                .andExpect(view().name("redirect:/admin/characters"))
                .andExpect(flash().attribute("errorMessage", "未找到对应角色"));
        mvc.perform(post("/admin/actors/batch-delete").session(session).param("ids", "2", "3"))
                .andExpect(flash().attribute("successMessage", "成功删除 1 条演员记录"));
    }

    @Test
    void feedbackCountIsSharedByPaginationAndTotal() throws Exception {
        when(admins.isSuperAdmin(7)).thenReturn(true);
        when(feedback.countByStatus(1)).thenReturn(22);
        mvc.perform(get("/admin/feedback").session(session).param("tab", "resolved"))
                .andExpect(model().attribute("totalCount", 22))
                .andExpect(model().attribute("totalPages", 2))
                .andExpect(model().attribute("activeNav", "feedback-resolved"));
        verify(feedback).countByStatus(1);
    }

    @Test
    void emptyCatalogRetainsZeroPagesAndBlankKeyword() throws Exception {
        when(admins.isSuperAdmin(7)).thenReturn(true);
        mvc.perform(get("/admin/characters").session(session).param("keyword", "  "))
                .andExpect(view().name("admin/characters"))
                .andExpect(model().attribute("keyword", ""))
                .andExpect(model().attribute("totalPages", 0));
        verify(characters).getCharacters(1, 20);
        verify(characters).getTotalCount();
    }

    @Test
    void adminRoleFailureKeepsSpecificError() throws Exception {
        when(admins.isSuperAdmin(7)).thenReturn(true);
        when(admins.updateAdmin(any())).thenReturn(true);
        mvc.perform(post("/admin/admins/5").session(session).param("roleId", "8"))
                .andExpect(view().name("redirect:/admin/admins"))
                .andExpect(flash().attribute("errorMessage", "管理员权限更新失败"));
        verify(admins).updateAdminRole(5, 8);
    }
}
