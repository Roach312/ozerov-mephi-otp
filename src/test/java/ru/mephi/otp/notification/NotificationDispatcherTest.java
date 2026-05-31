package ru.mephi.otp.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;

import org.junit.jupiter.api.Test;

import ru.mephi.otp.exception.ApiException;
import ru.mephi.otp.model.Channel;
import ru.mephi.otp.model.User;

class NotificationDispatcherTest {

    /** Test double capturing the destination it was asked to send to. */
    private static class RecordingSender implements OtpSender {
        private final Channel channel;
        String lastDestination;
        String lastCode;

        RecordingSender(Channel channel) {
            this.channel = channel;
        }

        @Override
        public Channel channel() {
            return channel;
        }

        @Override
        public void send(String destination, String code) {
            this.lastDestination = destination;
            this.lastCode = code;
        }
    }

    private User userWith(String phone, String email, String chatId) {
        User user = new User();
        user.setUsername("alice");
        user.setPhone(phone);
        user.setEmail(email);
        user.setTelegramChatId(chatId);
        return user;
    }

    @Test
    void usesProfileEmailWhenNoOverride() {
        RecordingSender email = new RecordingSender(Channel.EMAIL);
        NotificationDispatcher dispatcher = new NotificationDispatcher(List.of(email));

        dispatcher.dispatch(Channel.EMAIL, userWith(null, "alice@example.com", null), null, "123456");

        assertThat(email.lastDestination).isEqualTo("alice@example.com");
        assertThat(email.lastCode).isEqualTo("123456");
    }

    @Test
    void overrideTakesPrecedenceOverProfile() {
        RecordingSender sms = new RecordingSender(Channel.SMS);
        NotificationDispatcher dispatcher = new NotificationDispatcher(List.of(sms));

        dispatcher.dispatch(Channel.SMS, userWith("+10000000000", null, null), "+19999999999", "654321");

        assertThat(sms.lastDestination).isEqualTo("+19999999999");
    }

    @Test
    void fileChannelDefaultsToUsername() {
        RecordingSender file = new RecordingSender(Channel.FILE);
        NotificationDispatcher dispatcher = new NotificationDispatcher(List.of(file));

        dispatcher.dispatch(Channel.FILE, userWith(null, null, null), null, "111111");

        assertThat(file.lastDestination).isEqualTo("alice");
    }

    @Test
    void throwsForUnsupportedChannel() {
        NotificationDispatcher dispatcher = new NotificationDispatcher(List.of());

        assertThatThrownBy(() ->
                dispatcher.dispatch(Channel.TELEGRAM, userWith(null, null, null), null, "1"))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("Unsupported channel");
    }
}
