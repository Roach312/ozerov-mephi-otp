package ru.mephi.otp.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;

class JwtServiceTest {

    private static final String SECRET = "test-secret-test-secret-test-secret-32bytes";

    @Test
    void generatesAndParsesToken() {
        JwtService service = new JwtService(SECRET, 3600);

        String token = service.generateToken("alice", "USER");
        Claims claims = service.parse(token);

        assertThat(service.extractUsername(token)).isEqualTo("alice");
        assertThat(claims.get("role", String.class)).isEqualTo("USER");
        assertThat(claims.getExpiration()).isAfter(claims.getIssuedAt());
    }

    @Test
    void rejectsExpiredToken() throws InterruptedException {
        JwtService service = new JwtService(SECRET, 1);
        String token = service.generateToken("bob", "USER");

        // Token lives 1 second; wait for it to expire.
        Thread.sleep(1500);

        assertThatThrownBy(() -> service.parse(token)).isInstanceOf(JwtException.class);
    }

    @Test
    void rejectsTokenSignedWithDifferentSecret() {
        JwtService issuer = new JwtService(SECRET, 3600);
        JwtService verifier = new JwtService("another-secret-another-secret-32bytes!!", 3600);

        String token = issuer.generateToken("carol", "ADMIN");

        assertThatThrownBy(() -> verifier.parse(token)).isInstanceOf(JwtException.class);
    }
}
