package ru.mephi.otp.dto;

import ru.mephi.otp.model.User;

public record UserResponse(
        Long id,
        String username,
        String role,
        String phone,
        String email,
        String telegramChatId
) {
    public static UserResponse from(User user) {
        return new UserResponse(
                user.getId(),
                user.getUsername(),
                user.getRole().name(),
                user.getPhone(),
                user.getEmail(),
                user.getTelegramChatId()
        );
    }
}
