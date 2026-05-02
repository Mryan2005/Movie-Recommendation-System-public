package top.movie.recommendation.portalmodule.security;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Data
@Component
@ConfigurationProperties(prefix = "auth.jwt")
public class JwtProperties {

    private String secret = "";
    private long expirationMinutes = 120;
    private long rememberExpirationMinutes = 43200;
}
