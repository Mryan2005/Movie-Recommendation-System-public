package top.movie.recommendation.adminmoduel.controller;

import com.opencsv.exceptions.CsvValidationException;
import org.springframework.ui.Model;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.io.IOException;
import java.util.List;
import java.util.function.ToIntFunction;

/** 约定同一组列表和表单的模板、字段名及操作提示。权限和业务操作由各页面控制器负责。 */
record AdminCrudPage(String section, String attribute, String label) {

    static String searchTerm(String keyword) {
        return keyword == null || keyword.isBlank() ? null : keyword.trim();
    }

    String list(Model model, List<?> items, String keyword, int page, int size, int total) {
        model.addAttribute(section, items);
        model.addAttribute("currentPage", page);
        model.addAttribute("pageSize", size);
        model.addAttribute("totalCount", total);
        model.addAttribute("totalPages", (int) Math.ceil((double) total / size));
        model.addAttribute("keyword", keyword == null ? "" : keyword);
        return "admin/" + section;
    }

    String form(Model model, Object item, Integer id) {
        model.addAttribute(attribute, item);
        model.addAttribute("formTitle", (id == null ? "新增" : "编辑") + label);
        model.addAttribute("formAction", "/admin/" + section + (id == null ? "" : "/" + id));
        return "admin/" + attribute + "-form";
    }

    String result(RedirectAttributes flash, String action, boolean success) {
        return success ? success(flash, action + label + "成功") : error(flash, action + label + "失败");
    }

    String missing(RedirectAttributes flash) {
        return error(flash, "未找到对应" + label);
    }

    String error(RedirectAttributes flash, String message) {
        flash.addFlashAttribute("errorMessage", message);
        return "redirect:/admin/" + section;
    }

    private String success(RedirectAttributes flash, String message) {
        flash.addFlashAttribute("successMessage", message);
        return "redirect:/admin/" + section;
    }

    String batchDelete(RedirectAttributes flash, List<Integer> ids, ToIntFunction<List<Integer>> delete) {
        if (ids == null || ids.isEmpty()) {
            return error(flash, "请选择要删除的" + label);
        }
        int count = delete.applyAsInt(ids);
        return success(flash, "成功删除 " + count + " 条" + label + "记录");
    }

    @FunctionalInterface
    interface CsvImporter {
        int importCsv(MultipartFile file) throws IOException, CsvValidationException;
    }

    String importCsv(RedirectAttributes flash, MultipartFile file, CsvImporter importer) {
        if (file == null || file.isEmpty()) {
            return error(flash, "请选择CSV文件");
        }
        String filename = file.getOriginalFilename();
        if (filename == null || !filename.toLowerCase().endsWith(".csv")) {
            return error(flash, "仅支持CSV文件");
        }
        try {
            int count = importer.importCsv(file);
            return success(flash, "成功导入 " + count + " 条" + label + "记录");
        } catch (IOException e) {
            return error(flash, "文件读取失败: " + e.getMessage());
        } catch (CsvValidationException e) {
            return error(flash, "CSV解析失败: " + e.getMessage());
        }
    }
}
