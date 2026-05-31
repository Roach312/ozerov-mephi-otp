package ru.mephi.otp.service;

import java.util.Locale;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import ru.mephi.otp.dao.UserDao;
import ru.mephi.otp.dto.AuthResponse;
import ru.mephi.otp.dto.LoginRequest;
import ru.mephi.otp.dto.RegisterRequest;
import ru.mephi.otp.exception.ApiException;
import ru.mephi.otp.model.Role;
import ru.mephi.otp.model.User;
import ru.mephi.otp.security.JwtService;

@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);

    private final UserDao userDao;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;

    public AuthService(UserDao userDao,
                       PasswordEncoder passwordEncoder,
                       AuthenticationManager authenticationManager,
                       JwtService jwtService) {
        this.userDao = userDao;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
    }

    public UserResult register(RegisterRequest request) {
        Role role = resolveRole(request.role());

        if (userDao.existsByUsername(request.username())) {
            throw ApiException.conflict("Username already taken: " + request.username());
        }
        if (role == Role.ADMIN && userDao.existsByRole(Role.ADMIN)) {
            throw ApiException.conflict("An administrator already exists; a second admin is not allowed");
        }

        User user = new User();
        user.setUsername(request.username());
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setRole(role);
        user.setPhone(request.phone());
        user.setEmail(request.email());
        user.setTelegramChatId(request.telegramChatId());

        User saved = userDao.save(user);
        log.info("Registered user '{}' with role {}", saved.getUsername(), saved.getRole());
        return new UserResult(saved.getId(), saved.getUsername(), saved.getRole().name());
    }

    public AuthResponse login(LoginRequest request) {
        try {
            authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(request.username(), request.password()));
        } catch (BadCredentialsException ex) {
            throw ApiException.unauthorized("Invalid username or password");
        }

        User user = userDao.findByUsername(request.username())
                .orElseThrow(() -> ApiException.unauthorized("Invalid username or password"));

        String token = jwtService.generateToken(user.getUsername(), user.getRole().name());
        log.info("User '{}' logged in", user.getUsername());
        return new AuthResponse(token, "Bearer", jwtService.getTtlSeconds(),
                user.getUsername(), user.getRole().name());
    }

    private Role resolveRole(String role) {
        if (role == null || role.isBlank()) {
            return Role.USER;
        }
        try {
            return Role.valueOf(role.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw ApiException.badRequest("Unknown role: " + role + " (expected ADMIN or USER)");
        }
    }

    public record UserResult(Long id, String username, String role) {
    }
}
