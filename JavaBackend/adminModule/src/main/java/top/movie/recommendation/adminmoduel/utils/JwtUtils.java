package top.movie.recommendation.adminmoduel.utils;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;
import top.movie.recommendation.adminmoduel.config.AdminJwtProperties;
import top.movie.recommendation.adminmoduel.dto.AdminTokenPayload;
import top.movie.recommendation.adminmoduel.entity.Admin;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import jakarta.annotation.PostConstruct;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

@Component
public class JwtUtils {
    private final ObjectMapper objectMapper;
    private final AdminJwtProperties properties;

    public JwtUtils(ObjectMapper objectMapper, AdminJwtProperties properties) {
        this.objectMapper = objectMapper;
        this.properties = properties;
    }

    @PostConstruct
    public void validateSecret() {
        getSecretOrThrow();
    }

    public String generateToken(Admin admin) {
        String secret = getSecretOrThrow();
        long exp = Instant.now().plusSeconds(properties.getExpirationMinutes() * 60).getEpochSecond();
        Map<String, Object> header = new LinkedHashMap<>();
        header.put("alg", "HS256");
        header.put("typ", "JWT");

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("sub", String.valueOf(admin.getId()));
        payload.put("username", admin.getUsername());
        payload.put("exp", exp);
        payload.put("iss", properties.getIssuer());

        String encodedHeader = encodeJson(header);
        String encodedPayload = encodeJson(payload);
        String unsignedToken = encodedHeader + "." + encodedPayload;
        String signature = sign(unsignedToken, secret);
        return unsignedToken + "." + signature;
    }

    public Optional<AdminTokenPayload> parseToken(String token) {
        if (token == null || token.isBlank()) {
            return Optional.empty();
        }
        String[] parts = token.split("\\.");
        if (parts.length != 3) {
            return Optional.empty();
        }
        String unsignedToken = parts[0] + "." + parts[1];
        String expectedSignature = sign(unsignedToken, getSecretOrThrow());
        byte[] expectedBytes = Base64.getUrlDecoder().decode(expectedSignature);
        byte[] actualBytes;
        try {
            actualBytes = Base64.getUrlDecoder().decode(parts[2]);
        } catch (IllegalArgumentException ex) {
            return Optional.empty();
        }
        if (!MessageDigest.isEqual(expectedBytes, actualBytes)) {
            return Optional.empty();
        }
        try {
            byte[] payloadBytes = Base64.getUrlDecoder().decode(parts[1]);
            AdminTokenPayload payload = objectMapper.readValue(payloadBytes, AdminTokenPayload.class);
            if (payload.getExp() == null || payload.getExp() <= Instant.now().getEpochSecond()) {
                return Optional.empty();
            }
            if (properties.getIssuer() != null && !properties.getIssuer().isBlank()) {
                if (payload.getIss() == null || !properties.getIssuer().equals(payload.getIss())) {
                    return Optional.empty();
                }
            }
            return Optional.of(payload);
        } catch (Exception ex) {
            return Optional.empty();
        }
    }

    private String encodeJson(Map<String, Object> value) {
        try {
            byte[] json = objectMapper.writeValueAsBytes(value);
            return Base64.getUrlEncoder().withoutPadding().encodeToString(json);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Failed to encode JWT payload.", ex);
        }
    }

    private String sign(String input, String secret) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] signatureBytes = mac.doFinal(input.getBytes(StandardCharsets.UTF_8));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(signatureBytes);
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to sign JWT token.", ex);
        }
    }

    private String getSecretOrThrow() {
        String secret = properties.getSecret();
        if (secret == null || secret.isBlank()) {
            throw new IllegalStateException("JWT secret is not configured.");
        }
        return secret;
    }
}
