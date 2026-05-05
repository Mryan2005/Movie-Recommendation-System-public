package top.movie.recommendation.adminmoduel.dto;

import lombok.Data;

@Data
public class AdminTokenPayload {
    private String sub;
    private String username;
    private Long exp;
    private String iss;

    public Integer getAdminId() {
        if (sub == null || sub.isBlank()) {
            return null;
        }
        try {
            return Integer.valueOf(sub);
        } catch (NumberFormatException ex) {
            return null;
        }
    }
}
