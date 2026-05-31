package ru.mephi.otp.notification;

import ru.mephi.otp.model.Channel;

/**
 * Strategy for delivering an OTP code through a particular {@link Channel}.
 */
public interface OtpSender {

    Channel channel();

    /**
     * Delivers the code to the given destination (phone number, email address, Telegram chat id,
     * or - for the file channel - an arbitrary recipient label).
     */
    void send(String destination, String code);
}
