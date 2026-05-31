package ru.mephi.otp;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class OtpFlowIntegrationTest extends AbstractPostgresIntegrationTest {

    private static final Pattern CODE_PATTERN = Pattern.compile("code=(\\d+)");

    @Autowired
    private TestRestTemplate rest;

    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void fullOtpProtectionFlow() throws Exception {
        // Register the single admin.
        ResponseEntity<String> adminReg = postJson("/api/auth/register",
                "{\"username\":\"admin\",\"password\":\"admin123\",\"role\":\"ADMIN\"}", null);
        assertThat(adminReg.getStatusCode()).isEqualTo(HttpStatus.CREATED);

        // A second admin must be rejected.
        ResponseEntity<String> secondAdmin = postJson("/api/auth/register",
                "{\"username\":\"admin2\",\"password\":\"admin123\",\"role\":\"ADMIN\"}", null);
        assertThat(secondAdmin.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);

        // Register a regular user.
        ResponseEntity<String> userReg = postJson("/api/auth/register",
                "{\"username\":\"alice\",\"password\":\"secret1\",\"role\":\"USER\","
                        + "\"email\":\"alice@example.com\",\"phone\":\"+10000000000\"}", null);
        assertThat(userReg.getStatusCode()).isEqualTo(HttpStatus.CREATED);

        String adminToken = login("admin", "admin123");
        String userToken = login("alice", "secret1");

        // Admin updates the OTP configuration.
        ResponseEntity<String> cfg = exchangeJson("/api/admin/otp-config", HttpMethod.PUT,
                "{\"codeLength\":6,\"ttlSeconds\":300}", adminToken);
        assertThat(cfg.getStatusCode()).isEqualTo(HttpStatus.OK);

        // Admin lists non-admin users.
        ResponseEntity<String> users = exchangeJson("/api/admin/users", HttpMethod.GET, null, adminToken);
        assertThat(users.getStatusCode()).isEqualTo(HttpStatus.OK);
        JsonNode usersJson = mapper.readTree(users.getBody());
        assertThat(usersJson.isArray()).isTrue();
        assertThat(usersJson.get(0).get("username").asText()).isEqualTo("alice");

        // A non-admin must be forbidden on the admin API (403, not 401, thanks to /error permit).
        ResponseEntity<String> forbidden = exchangeJson("/api/admin/users", HttpMethod.GET, null, userToken);
        assertThat(forbidden.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);

        // User generates an OTP through the FILE channel.
        ResponseEntity<String> gen = exchangeJson("/api/otp/generate", HttpMethod.POST,
                "{\"operationId\":\"op-123\",\"channel\":\"FILE\"}", userToken);
        assertThat(gen.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(mapper.readTree(gen.getBody()).get("status").asText()).isEqualTo("ACTIVE");

        String code = readLatestCodeFromFile();
        assertThat(code).hasSize(6);

        // Validate the code: success.
        ResponseEntity<String> validate = exchangeJson("/api/otp/validate", HttpMethod.POST,
                "{\"operationId\":\"op-123\",\"code\":\"" + code + "\"}", userToken);
        assertThat(validate.getStatusCode()).isEqualTo(HttpStatus.OK);
        JsonNode validateJson = mapper.readTree(validate.getBody());
        assertThat(validateJson.get("valid").asBoolean()).isTrue();
        assertThat(validateJson.get("status").asText()).isEqualTo("USED");

        // Re-validating the same code now fails (it was consumed).
        ResponseEntity<String> revalidate = exchangeJson("/api/otp/validate", HttpMethod.POST,
                "{\"operationId\":\"op-123\",\"code\":\"" + code + "\"}", userToken);
        assertThat(mapper.readTree(revalidate.getBody()).get("valid").asBoolean()).isFalse();
    }

    @Test
    void unauthenticatedRequestIsRejected() {
        ResponseEntity<String> response = exchangeJson("/api/otp/generate", HttpMethod.POST,
                "{\"channel\":\"FILE\"}", null);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    private String login(String username, String password) throws Exception {
        ResponseEntity<String> response = postJson("/api/auth/login",
                "{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}", null);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        return mapper.readTree(response.getBody()).get("token").asText();
    }

    private String readLatestCodeFromFile() throws Exception {
        Path file = Path.of(System.getProperty("java.io.tmpdir"), "otp-codes-test.txt");
        List<String> lines = Files.readAllLines(file);
        Matcher matcher = CODE_PATTERN.matcher(lines.get(lines.size() - 1));
        assertThat(matcher.find()).isTrue();
        return matcher.group(1);
    }

    private ResponseEntity<String> postJson(String path, String body, String token) {
        return exchangeJson(path, HttpMethod.POST, body, token);
    }

    private ResponseEntity<String> exchangeJson(String path, HttpMethod method, String body, String token) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        if (token != null) {
            headers.setBearerAuth(token);
        }
        HttpEntity<String> entity = new HttpEntity<>(body, headers);
        return rest.exchange(path, method, entity, String.class);
    }
}
