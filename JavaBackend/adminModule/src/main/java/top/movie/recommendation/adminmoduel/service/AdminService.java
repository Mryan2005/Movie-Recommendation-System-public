package top.movie.recommendation.adminmoduel.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import top.movie.recommendation.adminmoduel.dto.AdminProfileResponse;
import top.movie.recommendation.adminmoduel.entity.Admin;
import top.movie.recommendation.adminmoduel.entity.AdminRole;
import top.movie.recommendation.adminmoduel.mapper.AdminMapper;
import top.movie.recommendation.adminmoduel.mapper.AdminRoleMapper;
import top.movie.recommendation.adminmoduel.utils.PasswordUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class AdminService {

    @Autowired
    private AdminMapper adminMapper;

    @Autowired
    private PasswordUtils passwordUtils;

    @Autowired
    private AdminRoleMapper adminRoleMapper;

    public Admin authenticate(String username, String password) {
        Admin admin = adminMapper.findByUsername(username);
        if (admin != null) {
            if (passwordUtils.checkPassword(password, admin.getPassword())) {
                return admin;
            }
        }
        return null;
    }

    public boolean registerAdmin(String username, String rawPassword, String email) {
        if (adminMapper.findByUsername(username) != null) {
            return false;
        }

        Admin newAdmin = new Admin();
        newAdmin.setUsername(username);
        // 用户注册密码需要使用加密算法进行处理，禁止明文存储
        newAdmin.setPassword(passwordUtils.encodePassword(rawPassword));
        newAdmin.setEmail(email);
        newAdmin.setCreatedAt(LocalDateTime.now());
        newAdmin.setUpdatedAt(LocalDateTime.now());

        return adminMapper.insertAdmin(newAdmin) > 0;
    }

    public AdminProfileResponse buildProfile(Admin admin) {
        if (admin == null) {
            return null;
        }
        AdminProfileResponse response = new AdminProfileResponse();
        response.setId(admin.getId());
        response.setUsername(admin.getUsername());
        response.setEmail(admin.getEmail());
        List<AdminRole> roles = adminRoleMapper.findRolesByAdminId(admin.getId());
        if (roles == null) {
            response.setRoles(List.of());
        } else {
            response.setRoles(roles.stream().map(AdminRole::getName).collect(Collectors.toList()));
        }
        return response;
    }

    public AdminProfileResponse getProfileById(Integer adminId) {
        if (adminId == null) {
            return null;
        }
        Admin admin = adminMapper.findById(adminId);
        return buildProfile(admin);
    }

    public List<Admin> getAdmins() {
        return adminMapper.findAll();
    }

    public Admin getAdmin(Integer id) {
        if (id == null) {
            return null;
        }
        return adminMapper.findById(id);
    }

    public boolean createAdmin(Admin admin) {
        if (admin == null || !StringUtils.hasText(admin.getUsername())
                || !StringUtils.hasText(admin.getPassword()) || !StringUtils.hasText(admin.getEmail())) {
            return false;
        }
        if (adminMapper.findByUsername(admin.getUsername()) != null) {
            return false;
        }
        LocalDateTime now = LocalDateTime.now();
        admin.setPassword(passwordUtils.encodePassword(admin.getPassword()));
        admin.setCreatedAt(now);
        admin.setUpdatedAt(now);
        return adminMapper.insertAdmin(admin) > 0;
    }

    public boolean updateAdmin(Admin admin) {
        if (admin == null || admin.getId() == null) {
            return false;
        }
        Admin existing = adminMapper.findById(admin.getId());
        if (existing == null) {
            return false;
        }
        admin.setUpdatedAt(LocalDateTime.now());
        admin.setCreatedAt(existing.getCreatedAt());
        if (!StringUtils.hasText(admin.getEmail())) {
            admin.setEmail(existing.getEmail());
        }
        if (!StringUtils.hasText(admin.getPassword())) {
            admin.setPassword(existing.getPassword());
        } else {
            admin.setPassword(passwordUtils.encodePassword(admin.getPassword()));
        }
        return adminMapper.updateAdmin(admin) > 0;
    }

    public boolean deleteAdmin(Integer id) {
        if (id == null) {
            return false;
        }
        return adminMapper.deleteById(id) > 0;
    }
}
