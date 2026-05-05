package top.movie.recommendation.adminmoduel.dto;

import lombok.Data;

@Data
public class AdminLoginResponse {
    private String token;
    private AdminProfileResponse profile;
}
