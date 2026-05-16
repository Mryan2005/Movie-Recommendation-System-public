package top.movie.recommendation.adminmoduel.service;

import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import top.movie.recommendation.adminmoduel.entity.User;
import top.movie.recommendation.adminmoduel.mapper.UserMapper;
import top.movie.recommendation.adminmoduel.utils.PasswordUtils;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class AdminUserService {
    private final UserMapper userMapper;
    private final PasswordUtils passwordUtils;

    public AdminUserService(UserMapper userMapper, PasswordUtils passwordUtils) {
        this.userMapper = userMapper;
        this.passwordUtils = passwordUtils;
    }

    public List<User> getUsers() {
        return userMapper.findAllActive();
    }

    public User getUser(Integer id) {
        if (id == null) {
            return null;
        }
        return userMapper.findById(id);
    }

    public boolean createUser(User user) {
        if (user == null) {
            return false;
        }
        if (!StringUtils.hasText(user.getUsername()) || !StringUtils.hasText(user.getPassword()) || !StringUtils.hasText(user.getEmail())) {
            return false;
        }
        LocalDateTime now = LocalDateTime.now();
        user.setCreatedAt(now);
        user.setUpdatedAt(now);
        user.setIsDeleted(false);
        normalizeUser(user);
        user.setPassword(passwordUtils.encodePassword(user.getPassword()));
        return userMapper.insertUser(user) > 0;
    }

    public boolean updateUser(User user) {
        if (user == null || user.getId() == null) {
            return false;
        }
        if (!StringUtils.hasText(user.getUsername())) {
            return false;
        }
        User existing = userMapper.findById(user.getId());
        if (existing == null) {
            return false;
        }
        if (!StringUtils.hasText(user.getEmail())) {
            user.setEmail(existing.getEmail());
        }
        normalizeUser(user);
        user.setUpdatedAt(LocalDateTime.now());
        user.setCreatedAt(existing.getCreatedAt());
        user.setIsDeleted(existing.getIsDeleted());
        if (user.getPassword() == null || user.getPassword().isBlank()) {
            user.setPassword(existing.getPassword());
        } else {
            user.setPassword(passwordUtils.encodePassword(user.getPassword()));
        }
        return userMapper.updateUser(user) > 0;
    }

    public boolean deleteUser(Integer id) {
        if (id == null) {
            return false;
        }
        return userMapper.softDeleteById(id, LocalDateTime.now()) > 0;
    }

    public List<User> getUsers(int page, int size) {
        return userMapper.findPage((page - 1) * size, size);
    }

    public int getTotalCount() {
        return userMapper.countAll();
    }

    public List<User> searchUsers(String keyword, int page, int size) {
        return userMapper.searchByUsername(keyword, (page - 1) * size, size);
    }

    public int getSearchCount(String keyword) {
        return userMapper.countByUsername(keyword);
    }

    public int deleteUsers(List<Integer> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        userMapper.deleteFavoriteRefs(ids);
        userMapper.deleteMovieRatingRefs(ids);
        userMapper.deleteActorRatingRefs(ids);
        userMapper.deleteCharRatingRefs(ids);
        return userMapper.deleteByIds(ids);
    }

    private void normalizeUser(User user) {
        if (!StringUtils.hasText(user.getNickname())) {
            user.setNickname(user.getUsername());
        }
        if (user.getSex() == null) {
            user.setSex(0);
        }
        if (user.getAge() == null) {
            user.setAge(0);
        }
        if (user.getAvatar() == null) {
            user.setAvatar("");
        }
        if (user.getCity() == null) {
            user.setCity("");
        }
        if (user.getPersonalSignature() == null) {
            user.setPersonalSignature("");
        }
        if (user.getSelfIntroduction() == null) {
            user.setSelfIntroduction("");
        }
    }
}
