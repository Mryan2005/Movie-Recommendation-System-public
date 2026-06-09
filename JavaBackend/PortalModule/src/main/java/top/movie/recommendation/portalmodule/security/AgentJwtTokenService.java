package top.movie.recommendation.portalmodule.security;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import top.movie.recommendation.portalmodule.exception.BusinessException;
import top.movie.recommendation.portalmodule.model.Agent;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class AgentJwtTokenService {

    private static final TypeReference<Map<String, Object>> CLAIMS_TYPE = new TypeReference<>() {
    };

    private final ObjectMapper objectMapper;
    private final AgentJwtProperties agentJwtProperties;

    public TokenIssue issue(Agent agent, boolean remember) {
        Duration ttl = Duration.ofMinutes(remember
                ? agentJwtProperties.getExpirationMinutes()
                : agentJwtProperties.getExpirationMinutes());
        Instant now = Instant.now();
        Instant expiresAt = now.plus(ttl);

        Map<String, Object> header = new LinkedHashMap<>();
        header.put("alg", "HS256");
        header.put("typ", "JWT");

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("sub", agent.getId().toString());
        payload.put("username", agent.getUsername());
        payload.put("iat", now.getEpochSecond());
        payload.put("exp", expiresAt.getEpochSecond());

        String encodedHeader = encodeJson(header);
        String encodedPayload = encodeJson(payload);
        String unsignedToken = encodedHeader + "." + encodedPayload;
        return new TokenIssue(unsignedToken + "." + sign(unsignedToken), ttl.toSeconds());
    }

    public AgentTokenClaims parse(String token) {
        if (token == null || token.isBlank()) {
            throw unauthorized("Agent token is invalid");
        }

        String[] parts = token.split("\\.");
        if (parts.length != 3) {
            throw unauthorized("Agent token is invalid");
        }

        String unsignedToken = parts[0] + "." + parts[1];
        if (!MessageDigest.isEqual(sign(unsignedToken).getBytes(StandardCharsets.UTF_8),
                parts[2].getBytes(StandardCharsets.UTF_8))) {
            throw unauthorized("Agent token is invalid");
        }

        Map<String, Object> claims = decodePayload(parts[1]);
        long expiresAt = asLong(claims.get("exp"));
        if (expiresAt <= Instant.now().getEpochSecond()) {
            throw unauthorized("Agent token has expired");
        }

        Integer agentId = Integer.valueOf(String.valueOf(claims.get("sub")));
        String username = String.valueOf(claims.get("username"));
        return new AgentTokenClaims(agentId, username, Instant.ofEpochSecond(expiresAt));
    }

    private String encodeJson(Map<String, Object> value) {
        try {
            return base64UrlEncode(objectMapper.writeValueAsBytes(value));
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Failed to encode JWT payload", exception);
        }
    }

    private Map<String, Object> decodePayload(String encodedPayload) {
        try {
            byte[] decoded = Base64.getUrlDecoder().decode(encodedPayload);
            return objectMapper.readValue(decoded, CLAIMS_TYPE);
        } catch (IllegalArgumentException | IOException exception) {
            throw unauthorized("Agent token is invalid");
        }
    }

    private String sign(String unsignedToken) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secretBytes(), "HmacSHA256"));
            return base64UrlEncode(mac.doFinal(unsignedToken.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception exception) {
            throw new IllegalStateException("Failed to sign JWT token", exception);
        }
    }

    private byte[] secretBytes() {
        String secret = agentJwtProperties.getSecret();
        if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalStateException("agent.jwt.secret must contain at least 32 bytes");
        }
        return secret.getBytes(StandardCharsets.UTF_8);
    }

    private String base64UrlEncode(byte[] value) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(value);
    }

    private long asLong(Object value) {
        if (value instanceof Number number) {
            return number.longValue();
        }
        return Long.parseLong(String.valueOf(value));
    }

    private BusinessException unauthorized(String message) {
        return new BusinessException(40100, HttpStatus.UNAUTHORIZED, message);
    }

    public record TokenIssue(String token, long expiresIn) {
    }
}
