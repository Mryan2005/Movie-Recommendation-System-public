package top.movie.recommendation.adminmoduel.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Data
@Component
@ConfigurationProperties(prefix = "admin.jwt")
public class AdminJwtProperties {
    private String secret;
    private String issuer;
    private long expirationMinutes = 120;
}
