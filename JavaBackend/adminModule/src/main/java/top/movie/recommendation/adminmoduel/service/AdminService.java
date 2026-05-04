package top.movie.recommendation.adminmoduel.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import top.movie.recommendation.adminmoduel.entity.Admin;
import top.movie.recommendation.adminmoduel.mapper.AdminMapper;
import top.movie.recommendation.adminmoduel.utils.PasswordUtils;
import java.time.LocalDateTime;

@Service
public class AdminService {

    @Autowired
    private AdminMapper adminMapper;

    @Autowired
    private PasswordUtils passwordUtils;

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
}
