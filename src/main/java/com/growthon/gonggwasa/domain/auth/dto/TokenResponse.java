package com.growthon.gonggwasa.domain.auth.dto;

import com.growthon.gonggwasa.domain.user.dto.UserResponse;
import com.growthon.gonggwasa.domain.user.entity.User;

public record TokenResponse(
        String accessToken,
        String refreshToken,
        long expiresInSeconds,
        UserResponse user
) {
    public static TokenResponse of(
            String accessToken,
            String refreshToken,
            long expiresInSeconds,
            User user
    ) {
        return new TokenResponse(
                accessToken,
                refreshToken,
                expiresInSeconds,
                UserResponse.from(user)
        );
    }
}
