package top.movie.recommendation.adminmoduel.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import top.movie.recommendation.adminmoduel.dto.AdminProfileResponse;
import top.movie.recommendation.adminmoduel.entity.Admin;
import top.movie.recommendation.adminmoduel.entity.AdminOperationLog;
import top.movie.recommendation.adminmoduel.entity.AdminRole;
import top.movie.recommendation.adminmoduel.mapper.AdminOperationLogMapper;
import top.movie.recommendation.adminmoduel.mapper.AdminMapper;
import top.movie.recommendation.adminmoduel.mapper.AdminRoleMapper;
import top.movie.recommendation.adminmoduel.utils.PasswordUtils;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class AdminService {

    public static final String ROLE_SUPER_ADMIN = "超级管理员";
    public static final String ROLE_CONTENT_ADMIN = "内容管理员";
    public static final String ROLE_USER_ADMIN = "用户管理员";
    public static final String ROLE_COMMUNITY_ADMIN = "社区管理员";
    public static final String ROLE_LEGACY_SYSTEM_ADMIN = "系统管理员";

    @Autowired
    private AdminMapper adminMapper;

    @Autowired
    private PasswordUtils passwordUtils;

    @Autowired
    private AdminRoleMapper adminRoleMapper;

    @Autowired
    private AdminOperationLogMapper adminOperationLogMapper;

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
        ensureDefaultRoles();
        Integer roleId = getRoleIdByName(ROLE_USER_ADMIN);
        if (roleId == null) {
            return false;
        }
        return createAdmin(username, rawPassword, email, roleId) != null;
    }

    public boolean registerSuperAdmin(String username, String rawPassword, String email) {
        ensureDefaultRoles();
        Integer roleId = getRoleIdByName(ROLE_SUPER_ADMIN);
        if (roleId == null) {
            return false;
        }
        Admin admin = createAdmin(username, rawPassword, email, roleId);
        if (admin == null || admin.getId() == null) {
            return false;
        }
        logOperation(admin.getId(), "创建超级管理员并分配角色：" + ROLE_SUPER_ADMIN);
        return true;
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

    public List<String> getRoleNamesByAdminId(Integer adminId) {
        if (adminId == null) {
            return List.of();
        }
        List<AdminRole> roles = adminRoleMapper.findRolesByAdminId(adminId);
        if (roles == null) {
            return List.of();
        }
        return roles.stream().map(AdminRole::getName).collect(Collectors.toList());
    }

    public boolean hasAnyRole(Integer adminId, String... requiredRoles) {
        if (requiredRoles == null || requiredRoles.length == 0) {
            return true;
        }
        if (isSuperAdmin(adminId)) {
            return true;
        }
        List<String> roles = getRoleNamesByAdminId(adminId);
        for (String requiredRole : requiredRoles) {
            if (roles.contains(requiredRole)) {
                return true;
            }
        }
        return false;
    }

    public List<AdminRole> getAvailableRoles() {
        ensureDefaultRoles();
        return adminRoleMapper.findAll();
    }

    public boolean isSuperAdmin(Integer adminId) {
        if (adminId == null) {
            return false;
        }
        List<String> roles = getRoleNamesByAdminId(adminId);
        return roles.contains(ROLE_SUPER_ADMIN) || roles.contains(ROLE_LEGACY_SYSTEM_ADMIN);
    }

    public Integer getPrimaryRoleId(Integer adminId) {
        if (adminId == null) {
            return null;
        }
        Admin admin = adminMapper.findById(adminId);
        return admin == null ? null : admin.getRoleId();
    }

    public boolean updateAdminRole(Integer adminId, Integer roleId) {
        if (adminId == null || roleId == null) {
            return false;
        }
        ensureDefaultRoles();
        AdminRole role = adminRoleMapper.findById(roleId);
        if (role == null) {
            return false;
        }
        return adminMapper.updateRoleId(adminId, roleId, LocalDateTime.now()) > 0;
    }

    public Map<Integer, String> getAdminRoleNameMap(List<Admin> admins) {
        Map<Integer, String> roleMap = new HashMap<>();
        if (admins == null) {
            return roleMap;
        }
        for (Admin admin : admins) {
            if (admin == null || admin.getId() == null) {
                continue;
            }
            List<String> roles = getRoleNamesByAdminId(admin.getId());
            String roleName = roles.isEmpty() ? "未设置" : normalizeRoleName(roles.get(0));
            roleMap.put(admin.getId(), roleName);
        }
        return roleMap;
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
        ensureDefaultRoles();
        if (admin.getRoleId() == null) {
            return false;
        }
        if (adminRoleMapper.findById(admin.getRoleId()) == null) {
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

    public List<Admin> getAdmins(int page, int size) {
        return adminMapper.findPage((page - 1) * size, size);
    }

    public int getTotalCount() {
        return adminMapper.countAll();
    }

    public List<Admin> searchAdmins(String keyword, int page, int size) {
        return adminMapper.searchByUsername(keyword, (page - 1) * size, size);
    }

    public int getSearchCount(String keyword) {
        return adminMapper.countByUsername(keyword);
    }

    public int deleteAdmins(List<Integer> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        adminMapper.deleteRoleRefs(ids);
        return adminMapper.deleteByIds(ids);
    }

    private void ensureDefaultRoles() {
        int roleCount = adminRoleMapper.countRoles();
        if (roleCount == 0) {
            insertRole(ROLE_SUPER_ADMIN, "拥有所有权限，可管理管理员账号与用户账号");
            insertRole(ROLE_CONTENT_ADMIN, "负责管理电影、角色和演员的信息");
            insertRole(ROLE_USER_ADMIN, "负责管理用户账号");
            insertRole(ROLE_COMMUNITY_ADMIN, "负责管理评论、评分等社区内容");
            return;
        }
        if (adminRoleMapper.findByName(ROLE_LEGACY_SYSTEM_ADMIN) != null
                && adminRoleMapper.findByName(ROLE_SUPER_ADMIN) == null) {
            adminRoleMapper.updateRoleByName(ROLE_LEGACY_SYSTEM_ADMIN, ROLE_SUPER_ADMIN,
                    "拥有所有权限，可管理管理员账号与用户账号");
        }
        createRoleIfMissing(ROLE_SUPER_ADMIN, "拥有所有权限，可管理管理员账号与用户账号");
        createRoleIfMissing(ROLE_CONTENT_ADMIN, "负责管理电影、角色和演员的信息");
        createRoleIfMissing(ROLE_USER_ADMIN, "负责管理用户账号");
        createRoleIfMissing(ROLE_COMMUNITY_ADMIN, "负责管理评论、评分等社区内容");
    }

    private void createRoleIfMissing(String name, String description) {
        if (adminRoleMapper.findByName(name) == null) {
            insertRole(name, description);
        }
    }

    private void insertRole(String name, String description) {
        AdminRole role = new AdminRole();
        role.setName(name);
        role.setDescription(description);
        adminRoleMapper.insertRole(role);
    }

    private Admin createAdmin(String username, String rawPassword, String email, Integer roleId) {
        if (adminMapper.findByUsername(username) != null) {
            return null;
        }
        if (roleId == null) {
            return null;
        }

        Admin newAdmin = new Admin();
        newAdmin.setUsername(username);
        // 用户注册密码需要使用加密算法进行处理，禁止明文存储
        newAdmin.setPassword(passwordUtils.encodePassword(rawPassword));
        newAdmin.setEmail(email);
        newAdmin.setRoleId(roleId);
        newAdmin.setCreatedAt(LocalDateTime.now());
        newAdmin.setUpdatedAt(LocalDateTime.now());

        if (adminMapper.insertAdmin(newAdmin) > 0) {
            return newAdmin;
        }
        return null;
    }

    private Integer getRoleIdByName(String roleName) {
        AdminRole role = adminRoleMapper.findByName(roleName);
        return role == null ? null : role.getId();
    }

    private String normalizeRoleName(String roleName) {
        if (ROLE_LEGACY_SYSTEM_ADMIN.equals(roleName)) {
            return ROLE_SUPER_ADMIN;
        }
        return roleName;
    }

    private void logOperation(Integer adminId, String operation) {
        if (adminId == null || operation == null) {
            return;
        }
        AdminOperationLog log = new AdminOperationLog();
        log.setAdminId(adminId);
        log.setOperation(operation);
        adminOperationLogMapper.insertLog(log);
    }
}
