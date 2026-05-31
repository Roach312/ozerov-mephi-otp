package ru.mephi.otp.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * Request to validate an OTP code. The code is matched against the caller's active codes,
 * optionally narrowed down by operation identifier.
 */
public record ValidateOtpRequest(
        String operationId,
        @NotBlank String code
) {
}
