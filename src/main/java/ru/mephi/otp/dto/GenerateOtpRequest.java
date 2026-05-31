package ru.mephi.otp.dto;

import jakarta.validation.constraints.NotNull;
import ru.mephi.otp.model.Channel;

/**
 * Request to generate an OTP code.
 *
 * @param operationId optional identifier of the operation being protected
 * @param channel     delivery channel (SMS, EMAIL, TELEGRAM or FILE)
 * @param destination optional explicit recipient address that overrides the value stored in the
 *                    user's profile (hybrid mode)
 */
public record GenerateOtpRequest(
        String operationId,
        @NotNull Channel channel,
        String destination
) {
}
