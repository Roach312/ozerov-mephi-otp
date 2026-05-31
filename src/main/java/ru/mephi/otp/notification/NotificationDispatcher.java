package ru.mephi.otp.notification;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Component;

import ru.mephi.otp.exception.ApiException;
import ru.mephi.otp.model.Channel;
import ru.mephi.otp.model.User;

/**
 * Routes an OTP code to the {@link OtpSender} matching the requested {@link Channel} and resolves
 * the recipient address using hybrid logic: an explicit override from the request takes precedence
 * over the value stored in the user's profile.
 */
@Component
public class NotificationDispatcher {

    private final Map<Channel, OtpSender> senders = new EnumMap<>(Channel.class);

    public NotificationDispatcher(List<OtpSender> senderBeans) {
        for (OtpSender sender : senderBeans) {
            senders.put(sender.channel(), sender);
        }
    }

    public void dispatch(Channel channel, User user, String overrideDestination, String code) {
        OtpSender sender = senders.get(channel);
        if (sender == null) {
            throw ApiException.badRequest("Unsupported channel: " + channel);
        }
        String destination = resolveDestination(channel, user, overrideDestination);
        sender.send(destination, code);
    }

    private String resolveDestination(Channel channel, User user, String overrideDestination) {
        if (overrideDestination != null && !overrideDestination.isBlank()) {
            return overrideDestination;
        }
        return switch (channel) {
            case SMS -> user.getPhone();
            case EMAIL -> user.getEmail();
            case TELEGRAM -> user.getTelegramChatId();
            case FILE -> user.getUsername();
        };
    }
}
