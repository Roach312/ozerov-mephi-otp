package ru.mephi.otp.notification;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import ru.mephi.otp.model.Channel;

class FileSenderTest {

    @Test
    void appendsCodeToFile(@TempDir Path tempDir) throws Exception {
        Path file = tempDir.resolve("otp-codes.txt");
        FileSender sender = new FileSender(file.toString());

        sender.send("alice", "123456");
        sender.send("bob", "654321");

        assertThat(sender.channel()).isEqualTo(Channel.FILE);
        var lines = Files.readAllLines(file);
        assertThat(lines).hasSize(2);
        assertThat(lines.get(0)).contains("to=alice").contains("code=123456");
        assertThat(lines.get(1)).contains("to=bob").contains("code=654321");
    }
}
