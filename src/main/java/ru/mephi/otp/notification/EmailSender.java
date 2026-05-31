package ru.mephi.otp.notification;

import java.io.InputStream;
import java.util.Properties;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import jakarta.mail.Authenticator;
import jakarta.mail.Message;
import jakarta.mail.MessagingException;
import jakarta.mail.PasswordAuthentication;
import jakarta.mail.Session;
import jakarta.mail.Transport;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import ru.mephi.otp.exception.ApiException;
import ru.mephi.otp.model.Channel;

/**
 * Sends OTP codes over SMTP using Jakarta Mail (Angus Mail). Configured via {@code email.properties}.
 */
@Component
public class EmailSender implements OtpSender {

    private static final Logger log = LoggerFactory.getLogger(EmailSender.class);

    private final String username;
    private final String password;
    private final String fromEmail;
    private final Session session;

    public EmailSender() {
        Properties config = loadConfig();
        this.username = config.getProperty("email.username");
        this.password = config.getProperty("email.password");
        this.fromEmail = config.getProperty("email.from");
        this.session = Session.getInstance(config, new Authenticator() {
            @Override
            protected PasswordAuthentication getPasswordAuthentication() {
                return new PasswordAuthentication(username, password);
            }
        });
    }

    private Properties loadConfig() {
        try (InputStream in = EmailSender.class.getClassLoader().getResourceAsStream("email.properties")) {
            Properties props = new Properties();
            if (in != null) {
                props.load(in);
            } else {
                log.warn("email.properties not found on the classpath; EMAIL channel will fail until configured");
            }
            return props;
        } catch (Exception e) {
            throw new RuntimeException("Failed to load email configuration", e);
        }
    }

    @Override
    public Channel channel() {
        return Channel.EMAIL;
    }

    @Override
    public void send(String toEmail, String code) {
        if (toEmail == null || toEmail.isBlank()) {
            throw ApiException.badRequest("No email address available for the EMAIL channel");
        }
        try {
            Message message = new MimeMessage(session);
            message.setFrom(new InternetAddress(fromEmail));
            message.setRecipient(Message.RecipientType.TO, new InternetAddress(toEmail));
            message.setSubject("Your OTP Code");
            message.setText("Your verification code is: " + code);
            Transport.send(message);
            log.info("OTP code sent via email to {}", toEmail);
        } catch (MessagingException e) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, "Failed to send email: " + e.getMessage());
        }
    }
}
