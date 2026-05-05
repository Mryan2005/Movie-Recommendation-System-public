package top.movie.recommendation.adminmoduel.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class AdminWebConfig implements WebMvcConfigurer {
    private final AdminAuthInterceptor adminAuthInterceptor;
    private final AdminPageAuthInterceptor adminPageAuthInterceptor;

    public AdminWebConfig(AdminAuthInterceptor adminAuthInterceptor, AdminPageAuthInterceptor adminPageAuthInterceptor) {
        this.adminAuthInterceptor = adminAuthInterceptor;
        this.adminPageAuthInterceptor = adminPageAuthInterceptor;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(adminAuthInterceptor)
                .addPathPatterns("/api/admin/**")
                .excludePathPatterns("/api/admin/login");
        registry.addInterceptor(adminPageAuthInterceptor)
                .addPathPatterns("/admin/**")
                .excludePathPatterns(
                        "/admin/login",
                        "/admin/layui/**",
                        "/admin/font/**",
                        "/admin/styles.css",
                        "/admin/admin.js",
                        "/admin/login.js"
                );
    }
}
