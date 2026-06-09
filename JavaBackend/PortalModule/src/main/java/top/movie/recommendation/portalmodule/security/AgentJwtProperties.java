package top.movie.recommendation.portalmodule.security;

import jakarta.annotation.PostConstruct;
import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Base64;

@Data
@Component
@ConfigurationProperties(prefix = "agent.jwt")
public class AgentJwtProperties {

    private String secret = "";
    private long expirationMinutes = 120;
    private long rememberExpirationMinutes = 43200;

    @PostConstruct
    public void ensureSecret() {
        if (secret != null && secret.getBytes(StandardCharsets.UTF_8).length >= 32) {
            return;
        }
        byte[] bytes = new byte[32];
        new SecureRandom().nextBytes(bytes);
        secret = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
