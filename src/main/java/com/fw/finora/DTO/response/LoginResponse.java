package com.fw.finora.DTO.response;

import lombok.Builder;

@Builder
public record LoginResponse(
        Boolean isActive,
        String accessToken,
        String refreshToken,
        String tokenType,
        long expiresAt,
        UserInfo user
) {
    @Builder
    public record UserInfo(String email, String phoneNumber) {}
}