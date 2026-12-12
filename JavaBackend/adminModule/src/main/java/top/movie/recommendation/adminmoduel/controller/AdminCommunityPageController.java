package top.movie.recommendation.adminmoduel.controller;

import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import top.movie.recommendation.adminmoduel.service.AdminCommunityService;
import top.movie.recommendation.adminmoduel.service.AdminService;

import java.util.List;

@Controller
@RequestMapping("/admin")
@RequiredArgsConstructor
public class AdminCommunityPageController {
    private final AdminPageContext context;
    private final AdminCommunityService adminCommunityService;

    @GetMapping("/ratings")
    public String ratings(@RequestParam(value = "moviePage", defaultValue = "1") int moviePage,
                          @RequestParam(value = "actorPage", defaultValue = "1") int actorPage,
                          @RequestParam(value = "charPage", defaultValue = "1") int charPage,
                          @RequestParam(value = "commentPage", defaultValue = "1") int commentPage,
                          @RequestParam(value = "size", defaultValue = "20") int size,
                          Model model, HttpSession session) {
        String redirect = context.guardAccess(session, AdminService.ROLE_COMMUNITY_ADMIN);
        if (redirect != null) return redirect;
        context.apply(model, session, "ratings");

        model.addAttribute("movieRatings", adminCommunityService.getMovieRatings(moviePage, size));
        int movieTotal = adminCommunityService.getMovieRatingCount();
        model.addAttribute("movieTotalCount", movieTotal);
        model.addAttribute("movieTotalPages", (int) Math.ceil((double) movieTotal / size));
        model.addAttribute("moviePage", moviePage);

        model.addAttribute("actorRatings", adminCommunityService.getActorRatings(actorPage, size));
        int actorTotal = adminCommunityService.getActorRatingCount();
        model.addAttribute("actorTotalCount", actorTotal);
        model.addAttribute("actorTotalPages", (int) Math.ceil((double) actorTotal / size));
        model.addAttribute("actorPage", actorPage);

        model.addAttribute("characterRatings", adminCommunityService.getAnimeCharacterRatings(charPage, size));
        int charTotal = adminCommunityService.getAnimeCharacterRatingCount();
        model.addAttribute("charTotalCount", charTotal);
        model.addAttribute("charTotalPages", (int) Math.ceil((double) charTotal / size));
        model.addAttribute("charPage", charPage);

        // Comments
        model.addAttribute("comments", adminCommunityService.getComments(commentPage, size));
        int commentTotal = adminCommunityService.getCommentCount();
        model.addAttribute("commentTotalCount", commentTotal);
        model.addAttribute("commentTotalPages", (int) Math.ceil((double) commentTotal / size));
        model.addAttribute("commentPage", commentPage);

        model.addAttribute("pageSize", size);
        return "admin/ratings";
    }

    @PostMapping("/ratings/batch-block")
    public String batchBlockRatings(@RequestParam(value = "moviePairs", required = false) List<String> moviePairs,
                                     @RequestParam(value = "actorPairs", required = false) List<String> actorPairs,
                                     @RequestParam(value = "charPairs", required = false) List<String> charPairs,
                                     @RequestParam("blocked") boolean blocked,
                                     HttpSession session, RedirectAttributes redirectAttributes) {
        String redirect = context.guardAccess(session, AdminService.ROLE_COMMUNITY_ADMIN);
        if (redirect != null) return redirect;
        int count = 0;
        if (moviePairs != null) count += adminCommunityService.batchBlockMovieRatings(moviePairs, blocked);
        if (actorPairs != null) count += adminCommunityService.batchBlockActorRatings(actorPairs, blocked);
        if (charPairs != null) count += adminCommunityService.batchBlockAnimeCharacterRatings(charPairs, blocked);
        String action = blocked ? "屏蔽" : "解除屏蔽";
        redirectAttributes.addFlashAttribute("successMessage", "成功" + action + " " + count + " 条评分");
        return "redirect:/admin/ratings";
    }

    @GetMapping("/actor-reviews")
    public String actorReviews(@RequestParam(value = "page", defaultValue = "1") int page,
                               @RequestParam(value = "size", defaultValue = "20") int size,
                               @RequestParam(value = "keyword", required = false) String keyword,
                               @RequestParam(value = "ratingMin", required = false) Integer ratingMin,
                               @RequestParam(value = "ratingMax", required = false) Integer ratingMax,
                               @RequestParam(value = "blocked", required = false) Boolean blocked,
                               Model model, HttpSession session) {
        String redirect = context.guardAccess(session, AdminService.ROLE_COMMUNITY_ADMIN);
        if (redirect != null) return redirect;
        context.apply(model, session, "ratings");
        ReviewFilter filter = new ReviewFilter(keyword, ratingMin, ratingMax, blocked);
        int total;
        if (filter.active()) {
            model.addAttribute("ratings", adminCommunityService.searchActorRatings(keyword, ratingMin, ratingMax, blocked, page, size));
            total = adminCommunityService.countActorRatingsSearch(keyword, ratingMin, ratingMax, blocked);
        } else {
            model.addAttribute("ratings", adminCommunityService.getActorRatings(page, size));
            total = adminCommunityService.getActorRatingCount();
        }
        filter.apply(model, page, size, total);
        return "admin/actor-reviews";
    }

    @GetMapping("/character-reviews")
    public String characterReviews(@RequestParam(value = "page", defaultValue = "1") int page,
                                   @RequestParam(value = "size", defaultValue = "20") int size,
                                   @RequestParam(value = "keyword", required = false) String keyword,
                                   @RequestParam(value = "ratingMin", required = false) Integer ratingMin,
                                   @RequestParam(value = "ratingMax", required = false) Integer ratingMax,
                                   @RequestParam(value = "blocked", required = false) Boolean blocked,
                                   Model model, HttpSession session) {
        String redirect = context.guardAccess(session, AdminService.ROLE_COMMUNITY_ADMIN);
        if (redirect != null) return redirect;
        context.apply(model, session, "ratings");
        ReviewFilter filter = new ReviewFilter(keyword, ratingMin, ratingMax, blocked);
        int total;
        if (filter.active()) {
            model.addAttribute("ratings", adminCommunityService.searchCharRatings(keyword, ratingMin, ratingMax, blocked, page, size));
            total = adminCommunityService.countCharRatingsSearch(keyword, ratingMin, ratingMax, blocked);
        } else {
            model.addAttribute("ratings", adminCommunityService.getAnimeCharacterRatings(page, size));
            total = adminCommunityService.getAnimeCharacterRatingCount();
        }
        filter.apply(model, page, size, total);
        return "admin/character-reviews";
    }

    @GetMapping("/movie-reviews")
    public String movieReviews(@RequestParam(value = "page", defaultValue = "1") int page,
                               @RequestParam(value = "size", defaultValue = "20") int size,
                               @RequestParam(value = "keyword", required = false) String keyword,
                               @RequestParam(value = "ratingMin", required = false) Integer ratingMin,
                               @RequestParam(value = "ratingMax", required = false) Integer ratingMax,
                               @RequestParam(value = "blocked", required = false) Boolean blocked,
                               Model model, HttpSession session) {
        String redirect = context.guardAccess(session, AdminService.ROLE_COMMUNITY_ADMIN);
        if (redirect != null) return redirect;
        context.apply(model, session, "ratings");

        ReviewFilter filter = new ReviewFilter(keyword, ratingMin, ratingMax, blocked);
        int total;
        if (filter.active()) {
            model.addAttribute("comments", adminCommunityService.searchComments(keyword, ratingMin, ratingMax, page, size));
            total = adminCommunityService.countCommentsSearch(keyword, ratingMin, ratingMax);
        } else {
            model.addAttribute("comments", adminCommunityService.getComments(page, size));
            total = adminCommunityService.getCommentCount();
        }

        filter.apply(model, page, size, total);
        return "admin/movie-reviews";
    }

    @PostMapping("/ratings/movies/{userId}/{movieId}")
    public String updateMovieRating(@PathVariable("userId") Integer userId,
                                    @PathVariable("movieId") Integer movieId,
                                    @RequestParam("blocked") boolean blocked,
                                    HttpSession session,
                                    RedirectAttributes redirectAttributes) {
        String redirect = context.guardAccess(session, AdminService.ROLE_COMMUNITY_ADMIN);
        if (redirect != null) return redirect;
        if (!adminCommunityService.updateMovieRatingBlocked(userId, movieId, blocked)) {
            redirectAttributes.addFlashAttribute("errorMessage", "更新影视评分状态失败");
            return "redirect:/admin/movie-reviews";
        }
        redirectAttributes.addFlashAttribute("successMessage", "更新影视评分状态成功");
        return "redirect:/admin/movie-reviews";
    }

    @PostMapping("/ratings/movies/{userId}/{movieId}/delete")
    public String deleteMovieRating(@PathVariable("userId") Integer userId,
                                    @PathVariable("movieId") Integer movieId,
                                    HttpSession session,
                                    RedirectAttributes redirectAttributes) {
        String redirect = context.guardAccess(session, AdminService.ROLE_SUPER_ADMIN);
        if (redirect != null) return redirect;
        if (!adminCommunityService.deleteMovieRating(userId, movieId)) {
            redirectAttributes.addFlashAttribute("errorMessage", "删除评分失败");
        } else {
            redirectAttributes.addFlashAttribute("successMessage", "删除评分成功");
        }
        return "redirect:/admin/movie-reviews";
    }

    @PostMapping("/ratings/actors/{userId}/{actorId}")
    public String updateActorRating(@PathVariable("userId") Integer userId,
                                    @PathVariable("actorId") Integer actorId,
                                    @RequestParam("blocked") boolean blocked,
                                    HttpSession session,
                                    RedirectAttributes redirectAttributes) {
        String redirect = context.guardAccess(session, AdminService.ROLE_COMMUNITY_ADMIN);
        if (redirect != null) return redirect;
        adminCommunityService.updateActorRatingBlocked(userId, actorId, blocked);
        redirectAttributes.addFlashAttribute("successMessage", "更新成功");
        return "redirect:/admin/actor-reviews";
    }

    @PostMapping("/ratings/actors/{userId}/{actorId}/delete")
    public String deleteActorRating(@PathVariable("userId") Integer userId,
                                    @PathVariable("actorId") Integer actorId,
                                    HttpSession session, RedirectAttributes redirectAttributes) {
        String redirect = context.guardAccess(session, AdminService.ROLE_SUPER_ADMIN);
        if (redirect != null) return redirect;
        adminCommunityService.deleteActorRating(userId, actorId);
        redirectAttributes.addFlashAttribute("successMessage", "删除成功");
        return "redirect:/admin/actor-reviews";
    }

    @PostMapping("/ratings/characters/{userId}/{characterId}/delete")
    public String deleteCharRating(@PathVariable("userId") int userId,
                                   @PathVariable("characterId") int characterId,
                                   HttpSession session, RedirectAttributes redirectAttributes) {
        String redirect = context.guardAccess(session, AdminService.ROLE_SUPER_ADMIN);
        if (redirect != null) return redirect;
        adminCommunityService.deleteCharRating(userId, characterId);
        redirectAttributes.addFlashAttribute("successMessage", "删除成功");
        return "redirect:/admin/character-reviews";
    }

    @PostMapping("/ratings/characters/{userId}/{characterId}")
    public String updateCharacterRating(@PathVariable("userId") Integer userId,
                                        @PathVariable("characterId") Integer characterId,
                                        @RequestParam("blocked") boolean blocked,
                                        HttpSession session,
                                        RedirectAttributes redirectAttributes) {
        String redirect = context.guardAccess(session, AdminService.ROLE_COMMUNITY_ADMIN);
        if (redirect != null) return redirect;
        if (!adminCommunityService.updateAnimeCharacterRatingBlocked(userId, characterId, blocked)) {
            redirectAttributes.addFlashAttribute("errorMessage", "更新角色评分状态失败");
            return "redirect:/admin/ratings";
        }
        redirectAttributes.addFlashAttribute("successMessage", "更新角色评分状态成功");
        return "redirect:/admin/ratings";
    }

    @PostMapping("/comments/{id}/block")
    public String blockComment(@PathVariable("id") Integer id,
                               @RequestParam("blocked") boolean blocked,
                               HttpSession session, RedirectAttributes redirectAttributes) {
        String redirect = context.guardAccess(session, AdminService.ROLE_COMMUNITY_ADMIN);
        if (redirect != null) return redirect;
        adminCommunityService.updateCommentBlocked(id, blocked);
        redirectAttributes.addFlashAttribute("successMessage", blocked ? "已屏蔽" : "已恢复");
        return "redirect:/admin/movie-reviews";
    }

    @PostMapping("/comments/{id}/delete")
    public String deleteComment(@PathVariable("id") Integer id, HttpSession session, RedirectAttributes redirectAttributes) {
        String redirect = context.guardAccess(session, AdminService.ROLE_COMMUNITY_ADMIN);
        if (redirect != null) return redirect;
        if (!adminCommunityService.deleteComment(id)) {
            redirectAttributes.addFlashAttribute("errorMessage", "删除评论失败");
        } else {
            redirectAttributes.addFlashAttribute("successMessage", "删除评论成功");
        }
        return "redirect:/admin/movie-reviews";
    }

    @PostMapping("/comments/batch-delete")
    public String batchDeleteComments(@RequestParam("ids") List<Integer> ids, HttpSession session, RedirectAttributes redirectAttributes) {
        String redirect = context.guardAccess(session, AdminService.ROLE_COMMUNITY_ADMIN);
        if (redirect != null) return redirect;
        if (ids == null || ids.isEmpty()) {
            redirectAttributes.addFlashAttribute("errorMessage", "请选择要删除的评论");
            return "redirect:/admin/ratings";
        }
        int count = adminCommunityService.batchDeleteComments(ids);
        redirectAttributes.addFlashAttribute("successMessage", "成功删除 " + count + " 条评论");
        return "redirect:/admin/ratings";
    }

    /** 页面保留原始关键词，且 blocked=false 也表示启用了筛选。 */
    private record ReviewFilter(String keyword, Integer ratingMin, Integer ratingMax, Boolean blocked) {
        boolean active() {
            return StringUtils.hasText(keyword) || ratingMin != null || ratingMax != null || blocked != null;
        }

        void apply(Model model, int page, int size, int total) {
            model.addAttribute("totalCount", total);
            model.addAttribute("totalPages", Math.max(1, (int) Math.ceil((double) total / size)));
            model.addAttribute("currentPage", page);
            model.addAttribute("pageSize", size);
            model.addAttribute("keyword", keyword != null ? keyword : "");
            model.addAttribute("ratingMin", ratingMin);
            model.addAttribute("ratingMax", ratingMax);
            model.addAttribute("blocked", blocked);
        }
    }
}
