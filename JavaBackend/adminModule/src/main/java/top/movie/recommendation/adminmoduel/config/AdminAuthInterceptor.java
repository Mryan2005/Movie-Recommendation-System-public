package top.movie.recommendation.adminmoduel.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;
import top.movie.recommendation.adminmoduel.dto.ApiResponse;
import top.movie.recommendation.adminmoduel.dto.AdminTokenPayload;
import top.movie.recommendation.adminmoduel.utils.JwtUtils;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Optional;

@Component
public class AdminAuthInterceptor implements HandlerInterceptor {
    private final JwtUtils jwtUtils;
    private final ObjectMapper objectMapper;

    public AdminAuthInterceptor(JwtUtils jwtUtils, ObjectMapper objectMapper) {
        this.jwtUtils = jwtUtils;
        this.objectMapper = objectMapper;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        String authHeader = request.getHeader("Authorization");
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            writeUnauthorized(response);
            return false;
        }
        String token = authHeader.substring("Bearer ".length()).trim();
        Optional<AdminTokenPayload> payload = jwtUtils.parseToken(token);
        if (payload.isEmpty() || payload.get().getAdminId() == null) {
            writeUnauthorized(response);
            return false;
        }
        request.setAttribute("adminId", payload.get().getAdminId());
        request.setAttribute("adminUsername", payload.get().getUsername());
        return true;
    }

    private void writeUnauthorized(HttpServletResponse response) throws Exception {
        response.setStatus(HttpStatus.UNAUTHORIZED.value());
        response.setCharacterEncoding("UTF-8");
        response.setContentType("application/json");
        response.getWriter().write(objectMapper.writeValueAsString(ApiResponse.error("Unauthorized")));
    }
}
