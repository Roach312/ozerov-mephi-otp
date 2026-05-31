package ru.mephi.otp.dao;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import ru.mephi.otp.model.Role;
import ru.mephi.otp.model.User;

import java.sql.PreparedStatement;
import java.sql.Statement;

@Repository
public class UserDao {

    private final JdbcTemplate jdbc;

    public UserDao(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private static final RowMapper<User> ROW_MAPPER = (rs, rowNum) -> {
        User user = new User();
        user.setId(rs.getLong("id"));
        user.setUsername(rs.getString("username"));
        user.setPasswordHash(rs.getString("password_hash"));
        user.setRole(Role.valueOf(rs.getString("role")));
        user.setPhone(rs.getString("phone"));
        user.setEmail(rs.getString("email"));
        user.setTelegramChatId(rs.getString("telegram_chat_id"));
        OffsetDateTime createdAt = rs.getObject("created_at", OffsetDateTime.class);
        user.setCreatedAt(createdAt);
        return user;
    };

    public User save(User user) {
        String sql = "INSERT INTO users (username, password_hash, role, phone, email, telegram_chat_id) "
                + "VALUES (?, ?, ?, ?, ?, ?)";
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbc.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
            ps.setString(1, user.getUsername());
            ps.setString(2, user.getPasswordHash());
            ps.setString(3, user.getRole().name());
            ps.setString(4, user.getPhone());
            ps.setString(5, user.getEmail());
            ps.setString(6, user.getTelegramChatId());
            return ps;
        }, keyHolder);
        Number key = keyHolder.getKeyList().isEmpty() ? null : (Number) keyHolder.getKeys().get("id");
        if (key != null) {
            user.setId(key.longValue());
        }
        return user;
    }

    public Optional<User> findByUsername(String username) {
        String sql = "SELECT * FROM users WHERE username = ?";
        return jdbc.query(sql, ROW_MAPPER, username).stream().findFirst();
    }

    public Optional<User> findById(Long id) {
        String sql = "SELECT * FROM users WHERE id = ?";
        return jdbc.query(sql, ROW_MAPPER, id).stream().findFirst();
    }

    public boolean existsByUsername(String username) {
        String sql = "SELECT count(*) FROM users WHERE username = ?";
        Integer count = jdbc.queryForObject(sql, Integer.class, username);
        return count != null && count > 0;
    }

    public boolean existsByRole(Role role) {
        String sql = "SELECT count(*) FROM users WHERE role = ?";
        Integer count = jdbc.queryForObject(sql, Integer.class, role.name());
        return count != null && count > 0;
    }

    public List<User> findAllExcludingAdmins() {
        String sql = "SELECT * FROM users WHERE role <> ? ORDER BY id";
        return jdbc.query(sql, ROW_MAPPER, Role.ADMIN.name());
    }

    public int deleteById(Long id) {
        // OTP codes are removed automatically via ON DELETE CASCADE.
        String sql = "DELETE FROM users WHERE id = ?";
        return jdbc.update(sql, id);
    }
}
