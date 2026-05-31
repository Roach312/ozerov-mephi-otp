package ru.mephi.otp.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record OtpConfigRequest(
        @NotNull @Min(4) @Max(10) Integer codeLength,
        @NotNull @Min(1) Integer ttlSeconds
) {
}
