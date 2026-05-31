package ru.mephi.otp.dto;

import ru.mephi.otp.model.OtpConfig;

public record OtpConfigResponse(
        int codeLength,
        int ttlSeconds
) {
    public static OtpConfigResponse from(OtpConfig config) {
        return new OtpConfigResponse(config.getCodeLength(), config.getTtlSeconds());
    }
}
