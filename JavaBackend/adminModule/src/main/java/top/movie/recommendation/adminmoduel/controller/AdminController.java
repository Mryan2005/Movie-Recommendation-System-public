package top.movie.recommendation.adminmoduel.controller;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;
import top.movie.recommendation.adminmoduel.dto.AdminLoginResponse;
import top.movie.recommendation.adminmoduel.dto.AdminProfileResponse;
import top.movie.recommendation.adminmoduel.dto.ApiResponse;
import top.movie.recommendation.adminmoduel.dto.LoginRequest;
import top.movie.recommendation.adminmoduel.entity.Admin;
import top.movie.recommendation.adminmoduel.service.AdminService;
import top.movie.recommendation.adminmoduel.utils.JwtUtils;

@RestController
@RequestMapping("/api/admin")
public class AdminController {

    @Autowired
    private AdminService adminService;

    @Autowired
    private JwtUtils jwtUtils;

    @PostMapping("/login")
    public ResponseEntity<ApiResponse<AdminLoginResponse>> login(@RequestBody LoginRequest request) {
        if (request == null || !StringUtils.hasText(request.getUsername()) || !StringUtils.hasText(request.getPassword())) {
            return ResponseEntity.badRequest().body(ApiResponse.error("Username and password are required."));
        }
        Admin admin = adminService.authenticate(request.getUsername(), request.getPassword());
        if (admin == null) {
            return ResponseEntity.status(401).body(ApiResponse.error("Invalid credentials"));
        }
        AdminLoginResponse loginResponse = new AdminLoginResponse();
        loginResponse.setToken(jwtUtils.generateToken(admin));
        loginResponse.setProfile(adminService.buildProfile(admin));
        return ResponseEntity.ok(ApiResponse.success("Login successful", loginResponse));
    }

    @GetMapping("/profile")
    public ResponseEntity<ApiResponse<AdminProfileResponse>> profile(HttpServletRequest request) {
        Integer adminId = (Integer) request.getAttribute("adminId");
        if (adminId == null) {
            return ResponseEntity.status(401).body(ApiResponse.error("Unauthorized"));
        }
        AdminProfileResponse profile = adminService.getProfileById(adminId);
        if (profile == null) {
            return ResponseEntity.status(404).body(ApiResponse.error("Admin not found"));
        }
        return ResponseEntity.ok(ApiResponse.success(profile));
    }
}
