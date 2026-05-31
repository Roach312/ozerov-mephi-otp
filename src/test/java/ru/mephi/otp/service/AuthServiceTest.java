package ru.mephi.otp.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;

import ru.mephi.otp.dao.UserDao;
import ru.mephi.otp.dto.AuthResponse;
import ru.mephi.otp.dto.LoginRequest;
import ru.mephi.otp.dto.RegisterRequest;
import ru.mephi.otp.exception.ApiException;
import ru.mephi.otp.model.Role;
import ru.mephi.otp.model.User;
import ru.mephi.otp.security.JwtService;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserDao userDao;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private AuthenticationManager authenticationManager;

    @Mock
    private JwtService jwtService;

    @InjectMocks
    private AuthService authService;

    @Test
    void registerDefaultsToUserRoleAndHashesPassword() {
        when(userDao.existsByUsername("alice")).thenReturn(false);
        when(passwordEncoder.encode("secret1")).thenReturn("hashed");
        when(userDao.save(any(User.class))).thenAnswer(invocation -> {
            User u = invocation.getArgument(0);
            u.setId(1L);
            return u;
        });

        AuthService.UserResult result =
                authService.register(new RegisterRequest("alice", "secret1", null, null, null, null));

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userDao).save(captor.capture());
        assertThat(captor.getValue().getRole()).isEqualTo(Role.USER);
        assertThat(captor.getValue().getPasswordHash()).isEqualTo("hashed");
        assertThat(result.role()).isEqualTo("USER");
    }

    @Test
    void registerRejectsSecondAdmin() {
        when(userDao.existsByUsername("admin2")).thenReturn(false);
        when(userDao.existsByRole(Role.ADMIN)).thenReturn(true);

        assertThatThrownBy(() ->
                authService.register(new RegisterRequest("admin2", "secret1", "ADMIN", null, null, null)))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("administrator already exists");

        verify(userDao, never()).save(any());
    }

    @Test
    void registerRejectsDuplicateUsername() {
        when(userDao.existsByUsername("alice")).thenReturn(true);

        assertThatThrownBy(() ->
                authService.register(new RegisterRequest("alice", "secret1", "USER", null, null, null)))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("already taken");

        verify(userDao, never()).save(any());
    }

    @Test
    void loginReturnsTokenOnSuccess() {
        User user = new User();
        user.setUsername("alice");
        user.setRole(Role.USER);
        when(userDao.findByUsername("alice")).thenReturn(Optional.of(user));
        when(jwtService.generateToken("alice", "USER")).thenReturn("jwt-token");
        when(jwtService.getTtlSeconds()).thenReturn(3600L);

        AuthResponse response = authService.login(new LoginRequest("alice", "secret1"));

        assertThat(response.token()).isEqualTo("jwt-token");
        assertThat(response.role()).isEqualTo("USER");
        assertThat(response.expiresInSeconds()).isEqualTo(3600L);
    }

    @Test
    void loginRejectsBadCredentials() {
        when(authenticationManager.authenticate(any()))
                .thenThrow(new BadCredentialsException("bad"));

        assertThatThrownBy(() -> authService.login(new LoginRequest("alice", "wrong")))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("Invalid username or password");
    }
}
