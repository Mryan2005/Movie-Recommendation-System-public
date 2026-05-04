package top.movie.recommendation.adminmoduel.controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import top.movie.recommendation.adminmoduel.entity.Admin;
import top.movie.recommendation.adminmoduel.service.AdminService;
import top.movie.recommendation.adminmoduel.dto.LoginRequest;

@RestController
@RequestMapping("/api/admin")
public class AdminController {

    @Autowired
    private AdminService adminService;

    // TODO: 结合 JWT 增加认证，统一响应格式
    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestBody LoginRequest request) {
        Admin admin = adminService.authenticate(request.getUsername(), request.getPassword());
        if (admin != null) {
            // 返回模拟成功，实际应生成 JWT token 并统一响应格式
            return ResponseEntity.ok().body("{\"message\": \"Login successful\", \"token\": \"dummy-jwt-token\"}");
        }
        return ResponseEntity.status(401).body("{\"message\": \"Invalid credentials\"}");
    }
}
