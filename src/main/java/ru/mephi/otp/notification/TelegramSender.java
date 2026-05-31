package ru.mephi.otp.notification;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.Properties;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import ru.mephi.otp.exception.ApiException;
import ru.mephi.otp.model.Channel;

/**
 * Sends OTP codes through a Telegram bot using the Telegram Bot API. Configured via
 * {@code telegram.properties} (bot token and an optional default chat id).
 */
@Component
public class TelegramSender implements OtpSender {

    private static final Logger log = LoggerFactory.getLogger(TelegramSender.class);

    private final String apiUrl;
    private final String defaultChatId;
    private final HttpClient httpClient = HttpClient.newHttpClient();

    public TelegramSender() {
        Properties config = loadConfig();
        String token = config.getProperty("telegram.bot_token", "");
        this.defaultChatId = config.getProperty("telegram.chat_id", "");
        this.apiUrl = "https://api.telegram.org/bot" + token + "/sendMessage";
    }

    private Properties loadConfig() {
        try (InputStream in = TelegramSender.class.getClassLoader().getResourceAsStream("telegram.properties")) {
            Properties props = new Properties();
            if (in != null) {
                props.load(in);
            } else {
                log.warn("telegram.properties not found on the classpath; TELEGRAM channel will fail until configured");
            }
            return props;
        } catch (Exception e) {
            throw new RuntimeException("Failed to load Telegram configuration", e);
        }
    }

    @Override
    public Channel channel() {
        return Channel.TELEGRAM;
    }

    @Override
    public void send(String destination, String code) {
        String chatId = (destination == null || destination.isBlank()) ? defaultChatId : destination;
        if (chatId == null || chatId.isBlank()) {
            throw ApiException.badRequest("No Telegram chat id available for the TELEGRAM channel");
        }

        String message = String.format("Your confirmation code is: %s", code);
        String url = String.format("%s?chat_id=%s&text=%s", apiUrl, urlEncode(chatId), urlEncode(message));
        sendTelegramRequest(url);
    }

    private void sendTelegramRequest(String url) {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .GET()
                .build();
        try {
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            int statusCode = response.statusCode();
            if (statusCode != 200) {
                log.error("Telegram API error. Status code: {}, body: {}", statusCode, response.body());
                throw new ApiException(HttpStatus.BAD_GATEWAY,
                        "Telegram API returned status " + statusCode);
            }
            log.info("Telegram message sent successfully");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ApiException(HttpStatus.BAD_GATEWAY, "Telegram request interrupted");
        } catch (IOException e) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, "Failed to send Telegram message: " + e.getMessage());
        }
    }

    private static String urlEncode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
