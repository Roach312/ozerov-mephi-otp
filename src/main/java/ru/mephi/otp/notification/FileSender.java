package ru.mephi.otp.notification;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.OffsetDateTime;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import ru.mephi.otp.exception.ApiException;
import ru.mephi.otp.model.Channel;

/**
 * Appends generated codes to a file in the project root. This channel has no external
 * dependencies and is convenient for local testing.
 */
@Component
public class FileSender implements OtpSender {

    private static final Logger log = LoggerFactory.getLogger(FileSender.class);

    private final Path file;

    public FileSender(@Value("${app.notification.file.path:otp-codes.txt}") String filePath) {
        this.file = Path.of(filePath);
    }

    @Override
    public Channel channel() {
        return Channel.FILE;
    }

    @Override
    public void send(String destination, String code) {
        String recipient = (destination == null || destination.isBlank()) ? "unknown" : destination;
        String line = "%s | to=%s | code=%s%n".formatted(OffsetDateTime.now(), recipient, code);
        try {
            Files.writeString(file, line, StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            log.info("OTP code written to file {}", file.toAbsolutePath());
        } catch (IOException e) {
            throw new ApiException(org.springframework.http.HttpStatus.INTERNAL_SERVER_ERROR,
                    "Failed to write OTP code to file: " + e.getMessage());
        }
    }
}
