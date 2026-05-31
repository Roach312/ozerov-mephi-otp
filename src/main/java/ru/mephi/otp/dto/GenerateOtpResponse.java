package ru.mephi.otp.dto;

public record GenerateOtpResponse(
        Long codeId,
        String operationId,
        String channel,
        String status,
        String expiresAt,
        String message
) {
}
