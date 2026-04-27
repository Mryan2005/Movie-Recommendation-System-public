package top.movie.recommendation.portalmodule.service;

import org.springframework.stereotype.Service;
import top.movie.recommendation.portalmodule.dto.ApiResponse;
import top.movie.recommendation.portalmodule.dto.AuthLoginRequest;
import top.movie.recommendation.portalmodule.dto.AuthRegisterRequest;
import top.movie.recommendation.portalmodule.dto.AuthUserResponse;

import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class InMemoryAuthService {

    private final Map<String, StoredUser> users = new ConcurrentHashMap<>();

    public ApiResponse<AuthUserResponse> register(AuthRegisterRequest request) {
        if (request == null) {
            return ApiResponse.failure("请求内容不能为空");
        }

        String username = trim(request.getUsername());
        String email = trim(request.getEmail());
        String password = trim(request.getPassword());
        String confirmPassword = trim(request.getConfirmPassword());

        if (username.isEmpty()) {
            return ApiResponse.failure("用户名不能为空");
        }
        if (password.isEmpty()) {
            return ApiResponse.failure("密码不能为空");
        }
        if (confirmPassword.isEmpty()) {
            return ApiResponse.failure("确认密码不能为空");
        }
        if (!password.equals(confirmPassword)) {
            return ApiResponse.failure("两次输入的密码不一致");
        }

        String key = normalizeUsername(username);
        StoredUser user = new StoredUser(username, email, password);
        StoredUser existingUser = users.putIfAbsent(key, user);
        if (existingUser != null) {
            return ApiResponse.failure("用户名已存在");
        }

        return ApiResponse.success("注册成功", new AuthUserResponse(user.username(), user.email()));
    }

    public ApiResponse<AuthUserResponse> login(AuthLoginRequest request) {
        if (request == null) {
            return ApiResponse.failure("请求内容不能为空");
        }

        String username = trim(request.getUsername());
        String password = trim(request.getPassword());

        if (username.isEmpty()) {
            return ApiResponse.failure("用户名不能为空");
        }
        if (password.isEmpty()) {
            return ApiResponse.failure("密码不能为空");
        }

        StoredUser user = users.get(normalizeUsername(username));
        if (user == null || !user.password().equals(password)) {
            return ApiResponse.failure("用户名或密码错误");
        }

        return ApiResponse.success("登录成功", new AuthUserResponse(user.username(), user.email()));
    }

    private String trim(String value) {
        return value == null ? "" : value.trim();
    }

    private String normalizeUsername(String username) {
        return username.toLowerCase(Locale.ROOT);
    }

    // Demo only: passwords are stored in memory as plain text and are lost on restart.
    // This is not suitable for production.
    private record StoredUser(String username, String email, String password) {
    }
}
