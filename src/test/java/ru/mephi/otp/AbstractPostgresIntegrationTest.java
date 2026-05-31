package ru.mephi.otp;

import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * Base class that boots a real PostgreSQL 17 instance via Testcontainers and wires it into the
 * Spring datasource using {@link ServiceConnection}. Requires a running Docker daemon.
 */
@Testcontainers
public abstract class AbstractPostgresIntegrationTest {

    @Container
    @ServiceConnection
    static final PostgreSQLContainer<?> POSTGRES =
            new PostgreSQLContainer<>("postgres:17");

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        // Keep generated OTP files out of the project root during tests.
        registry.add("app.notification.file.path",
                () -> System.getProperty("java.io.tmpdir") + "/otp-codes-test.txt");
        // Run the expiry scheduler frequently so the EXPIRED transition is observable in tests.
        registry.add("app.otp.expiry-check-interval-ms", () -> "1000");
    }
}
