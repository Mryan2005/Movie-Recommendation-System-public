package top.movie.recommendation.adminmoduel.dto;

import lombok.Data;
import java.util.List;

@Data
public class AdminProfileResponse {
    private Integer id;
    private String username;
    private String email;
    private List<String> roles;
}
