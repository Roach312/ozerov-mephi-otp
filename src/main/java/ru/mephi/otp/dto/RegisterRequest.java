package ru.mephi.otp.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        @NotBlank @Size(min = 3, max = 100) String username,
        @NotBlank @Size(min = 4, max = 100) String password,
        String role,
        String phone,
        @Email String email,
        String telegramChatId
) {
}
