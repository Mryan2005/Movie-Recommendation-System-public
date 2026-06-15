package top.movie.recommendation.portalmodule.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import top.movie.recommendation.portalmodule.dto.LoginRequest;
import top.movie.recommendation.portalmodule.dto.RegisterRequest;
import top.movie.recommendation.portalmodule.exception.BusinessException;
import top.movie.recommendation.portalmodule.mapper.UserFavoriteActorMapper;
import top.movie.recommendation.portalmodule.mapper.UserFavoriteAnimeCharacterMapper;
import top.movie.recommendation.portalmodule.mapper.UserMapper;
import top.movie.recommendation.portalmodule.model.User;
import top.movie.recommendation.portalmodule.security.JwtProperties;
import top.movie.recommendation.portalmodule.security.JwtTokenService;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserMapper userMapper;
    @Mock
    private UserFavoriteActorMapper userFavoriteActorMapper;
    @Mock
    private UserFavoriteAnimeCharacterMapper userFavoriteAnimeCharacterMapper;

    private AuthService authService;
    private PasswordEncoder passwordEncoder;

    @BeforeEach
    void setUp() {
        passwordEncoder = new BCryptPasswordEncoder();
        JwtProperties jwtProperties = new JwtProperties();
        jwtProperties.setSecret("test-secret-must-be-at-least-32-bytes-long");
        JwtTokenService jwtTokenService = new JwtTokenService(new ObjectMapper(), jwtProperties);
        UserSessionService userSessionService = new UserSessionService(userMapper, jwtTokenService);
        authService = new AuthService(userMapper, userFavoriteActorMapper, userFavoriteAnimeCharacterMapper,
                                      passwordEncoder, jwtTokenService, userSessionService);
    }

    @Test
    void registerCreatesUserWithHashedPasswordAndToken() {
        when(userMapper.countActiveByUsername("tester")).thenReturn(0);
        when(userMapper.countActiveByEmail("tester@example.com")).thenReturn(0);
        when(userMapper.insert(any(User.class))).thenAnswer(invocation -> {
            User user = invocation.getArgument(0);
            user.setId(7);
            return 1;
        });

        var response = authService.register(new RegisterRequest(
                "tester",
                "Tester@Example.com",
                "password123",
                "password123",
                null,
                null,
                null,
                null,
                null
        ));

        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
        verify(userMapper).insert(userCaptor.capture());
        User savedUser = userCaptor.getValue();

        assertThat(savedUser.getEmail()).isEqualTo("tester@example.com");
        assertThat(savedUser.getPassword()).isNotEqualTo("password123");
        assertThat(passwordEncoder.matches("password123", savedUser.getPassword())).isTrue();
        assertThat(savedUser.getSelfIntroduction()).isEqualTo("");
        assertThat(response.token()).isNotBlank();
        assertThat(response.user().id()).isEqualTo(7);
    }

    @Test
    void registerRejectsPasswordMismatch() {
        var request = new RegisterRequest("tester", "tester@example.com", "password123", "password124", null, null, null, null, null);

        assertThatThrownBy(() -> authService.register(request))
                .isInstanceOf(BusinessException.class)
                .hasMessage("两次输入的密码不一致");
    }

    @Test
    void loginRejectsWrongPassword() {
        User user = new User();
        user.setId(1);
        user.setUsername("tester");
        user.setEmail("tester@example.com");
        user.setPassword(passwordEncoder.encode("password123"));
        when(userMapper.findActiveByAccount("tester@example.com")).thenReturn(user);

        assertThatThrownBy(() -> authService.login(new LoginRequest("Tester@Example.com", "bad-password", false)))
                .isInstanceOf(BusinessException.class)
                .hasMessage("账号或密码错误");
    }

    @Test
    void loginReturnsBearerToken() {
        User user = new User();
        user.setId(1);
        user.setUsername("tester");
        user.setNickname("tester");
        user.setEmail("tester@example.com");
        user.setPassword(passwordEncoder.encode("password123"));
        user.setSex(0);
        user.setAge(0);
        user.setAvatar("");
        user.setCity("");
        user.setPersonalSignature("");
        user.setSelfIntroduction("");
        when(userMapper.findActiveByAccount("tester")).thenReturn(user);

        var response = authService.login(new LoginRequest("tester", "password123", true));

        assertThat(response.tokenType()).isEqualTo("Bearer");
        assertThat(response.token()).isNotBlank();
        assertThat(response.expiresIn()).isGreaterThan(0);
        assertThat(response.user().username()).isEqualTo("tester");
    }
}
