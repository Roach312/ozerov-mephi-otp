package ru.mephi.otp.dao;

import java.time.OffsetDateTime;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.List;
import java.util.Optional;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import ru.mephi.otp.model.Channel;
import ru.mephi.otp.model.OtpCode;
import ru.mephi.otp.model.OtpStatus;

@Repository
public class OtpCodeDao {

    private final JdbcTemplate jdbc;

    public OtpCodeDao(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private static final RowMapper<OtpCode> ROW_MAPPER = (rs, rowNum) -> {
        OtpCode code = new OtpCode();
        code.setId(rs.getLong("id"));
        code.setUserId(rs.getLong("user_id"));
        code.setOperationId(rs.getString("operation_id"));
        code.setCode(rs.getString("code"));
        code.setStatus(OtpStatus.valueOf(rs.getString("status")));
        code.setChannel(Channel.valueOf(rs.getString("channel")));
        code.setCreatedAt(rs.getObject("created_at", OffsetDateTime.class));
        code.setExpiresAt(rs.getObject("expires_at", OffsetDateTime.class));
        return code;
    };

    public OtpCode insert(OtpCode code) {
        String sql = "INSERT INTO otp_codes (user_id, operation_id, code, status, channel, expires_at) "
                + "VALUES (?, ?, ?, ?, ?, ?)";
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbc.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
            ps.setLong(1, code.getUserId());
            ps.setString(2, code.getOperationId());
            ps.setString(3, code.getCode());
            ps.setString(4, code.getStatus().name());
            ps.setString(5, code.getChannel().name());
            ps.setTimestamp(6, Timestamp.from(code.getExpiresAt().toInstant()));
            return ps;
        }, keyHolder);
        Number key = keyHolder.getKeyList().isEmpty() ? null : (Number) keyHolder.getKeys().get("id");
        if (key != null) {
            code.setId(key.longValue());
        }
        return code;
    }

    /**
     * Finds an active code belonging to the given user that matches the supplied code value,
     * optionally narrowed down by operation identifier. The most recent match is returned first.
     */
    public Optional<OtpCode> findActiveMatch(Long userId, String code, String operationId) {
        StringBuilder sql = new StringBuilder(
                "SELECT * FROM otp_codes WHERE user_id = ? AND code = ? AND status = 'ACTIVE'");
        if (operationId == null) {
            sql.append(" AND operation_id IS NULL");
        } else {
            sql.append(" AND operation_id = ?");
        }
        sql.append(" ORDER BY created_at DESC LIMIT 1");

        Object[] args = operationId == null
                ? new Object[]{userId, code}
                : new Object[]{userId, code, operationId};
        return jdbc.query(sql.toString(), ROW_MAPPER, args).stream().findFirst();
    }

    public List<OtpCode> findByUser(Long userId) {
        String sql = "SELECT * FROM otp_codes WHERE user_id = ? ORDER BY created_at DESC";
        return jdbc.query(sql, ROW_MAPPER, userId);
    }

    public void markUsed(Long id) {
        jdbc.update("UPDATE otp_codes SET status = 'USED' WHERE id = ?", id);
    }

    /**
     * Marks every still-ACTIVE code whose expiry is in the past as EXPIRED.
     *
     * @return number of codes transitioned to EXPIRED
     */
    public int markExpired() {
        String sql = "UPDATE otp_codes SET status = 'EXPIRED' WHERE status = 'ACTIVE' AND expires_at < now()";
        return jdbc.update(sql);
    }

    public int deleteByUserId(Long userId) {
        return jdbc.update("DELETE FROM otp_codes WHERE user_id = ?", userId);
    }
}
