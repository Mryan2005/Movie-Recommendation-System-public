package top.movie.recommendation.adminmoduel.config;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.servlet.view.RedirectView;

@ControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public RedirectView handleMaxUploadSizeExceeded(MaxUploadSizeExceededException ex,
                                                     RedirectAttributes attributes,
                                                     HttpServletRequest request) {
        attributes.addFlashAttribute("errorMessage", "文件大小超出限制（最大100MB）");
        String path = request.getRequestURI();
        String redirectPath = "/admin/movies";
        if (path.contains("/actors")) {
            redirectPath = "/admin/actors";
        } else if (path.contains("/characters")) {
            redirectPath = "/admin/characters";
        }
        return new RedirectView(redirectPath, true);
    }
}
