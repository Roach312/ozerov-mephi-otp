package ru.mephi.otp.dao;

import java.util.Optional;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import ru.mephi.otp.model.OtpConfig;

@Repository
public class OtpConfigDao {

    /** The configuration table always holds exactly one row, identified by this fixed id. */
    private static final int CONFIG_ID = 1;

    private final JdbcTemplate jdbc;

    public OtpConfigDao(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private static final RowMapper<OtpConfig> ROW_MAPPER = (rs, rowNum) ->
            new OtpConfig(rs.getInt("code_length"), rs.getInt("ttl_seconds"));

    public Optional<OtpConfig> find() {
        String sql = "SELECT code_length, ttl_seconds FROM otp_config WHERE id = ?";
        return jdbc.query(sql, ROW_MAPPER, CONFIG_ID).stream().findFirst();
    }

    public void update(OtpConfig config) {
        // Upsert keeps the single-row invariant even if the row was never seeded.
        String sql = "INSERT INTO otp_config (id, code_length, ttl_seconds) VALUES (?, ?, ?) "
                + "ON CONFLICT (id) DO UPDATE SET code_length = EXCLUDED.code_length, "
                + "ttl_seconds = EXCLUDED.ttl_seconds";
        jdbc.update(sql, CONFIG_ID, config.getCodeLength(), config.getTtlSeconds());
    }
}
