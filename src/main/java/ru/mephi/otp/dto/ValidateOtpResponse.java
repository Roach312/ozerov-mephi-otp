package ru.mephi.otp.dto;

public record ValidateOtpResponse(
        boolean valid,
        String status,
        String message
) {
}
