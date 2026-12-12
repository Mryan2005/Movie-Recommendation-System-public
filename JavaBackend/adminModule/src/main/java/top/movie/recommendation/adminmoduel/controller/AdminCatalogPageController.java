package top.movie.recommendation.adminmoduel.controller;

import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import top.movie.recommendation.adminmoduel.service.AdminService;

import java.util.List;
import java.util.function.Function;
import java.util.function.IntSupplier;
import java.util.function.Supplier;
import java.util.function.ToIntFunction;

/**
 * 影视、演员、角色共用的内容管理流程。子类声明资源路径、表单实体和具体服务，
 * 查询与变更都在权限检查之后执行。用户、管理员表单有独立的密码和权限处理。
 */
@RequiredArgsConstructor
public abstract class AdminCatalogPageController<T> {
    private final AdminPageContext context;
    private final AdminCrudPage page;
    private final Queries<T> queries;
    private final Actions<T> actions;

    @FunctionalInterface
    interface Search<T> {
        List<T> find(String keyword, int page, int size);
    }

    @FunctionalInterface
    interface PageLoader<T> {
        List<T> load(int page, int size);
    }

    @FunctionalInterface
    interface Mutation<T> {
        boolean execute(T item);
    }

    record Queries<T>(PageLoader<T> list, IntSupplier count, Search<T> search,
                      ToIntFunction<String> countSearch, Function<Integer, T> find) {}

    record Actions<T>(Supplier<T> newForm, Mutation<T> create, Mutation<T> update,
                      Mutation<Integer> delete, ToIntFunction<List<Integer>> deleteMany,
                      AdminCrudPage.CsvImporter importCsv) {}

    @GetMapping
    public String list(@RequestParam(value = "page", defaultValue = "1") int number,
                       @RequestParam(value = "size", defaultValue = "20") int size,
                       @RequestParam(value = "keyword", required = false) String keyword,
                       Model model, HttpSession session) {
        String redirect = context.guardAccess(session, AdminService.ROLE_CONTENT_ADMIN);
        if (redirect != null) return redirect;
        context.apply(model, session, page.section());
        String query = AdminCrudPage.searchTerm(keyword);
        if (query == null) {
            return page.list(model, queries.list.load(number, size), "", number, size, queries.count.getAsInt());
        }
        return page.list(model, queries.search.find(query, number, size), query, number, size,
                queries.countSearch.applyAsInt(query));
    }

    @GetMapping("/new")
    public String newForm(Model model, HttpSession session) {
        String redirect = context.guardAccess(session, AdminService.ROLE_CONTENT_ADMIN);
        if (redirect != null) return redirect;
        context.apply(model, session, page.section());
        return page.form(model, actions.newForm.get(), null);
    }

    @GetMapping("/{id}/edit")
    public String edit(@PathVariable("id") Integer id, Model model, HttpSession session, RedirectAttributes flash) {
        String redirect = context.guardAccess(session, AdminService.ROLE_CONTENT_ADMIN);
        if (redirect != null) return redirect;
        T item = queries.find.apply(id);
        if (item == null) return page.missing(flash);
        context.apply(model, session, page.section());
        return page.form(model, item, id);
    }

    @PostMapping
    public String create(T item, HttpSession session, RedirectAttributes flash) {
        String redirect = context.guardAccess(session, AdminService.ROLE_CONTENT_ADMIN);
        if (redirect != null) return redirect;
        return page.result(flash, "新增", actions.create.execute(item));
    }

    @PostMapping("/{id}")
    public String update(@PathVariable("id") Integer id, T item, HttpSession session, RedirectAttributes flash) {
        String redirect = context.guardAccess(session, AdminService.ROLE_CONTENT_ADMIN);
        if (redirect != null) return redirect;
        setId(item, id);
        return page.result(flash, "更新", actions.update.execute(item));
    }

    abstract void setId(T item, Integer id);

    @PostMapping("/{id}/delete")
    public String delete(@PathVariable("id") Integer id, HttpSession session, RedirectAttributes flash) {
        String redirect = context.guardAccess(session, AdminService.ROLE_CONTENT_ADMIN);
        if (redirect != null) return redirect;
        return page.result(flash, "删除", actions.delete.execute(id));
    }

    @PostMapping("/batch-delete")
    public String batchDelete(@RequestParam("ids") List<Integer> ids, HttpSession session, RedirectAttributes flash) {
        String redirect = context.guardAccess(session, AdminService.ROLE_CONTENT_ADMIN);
        if (redirect != null) return redirect;
        return page.batchDelete(flash, ids, actions.deleteMany);
    }

    @PostMapping("/import")
    public String importCsv(@RequestParam("file") MultipartFile file, HttpSession session, RedirectAttributes flash) {
        String redirect = context.guardAccess(session, AdminService.ROLE_CONTENT_ADMIN);
        if (redirect != null) return redirect;
        return page.importCsv(flash, file, actions.importCsv);
    }
}
