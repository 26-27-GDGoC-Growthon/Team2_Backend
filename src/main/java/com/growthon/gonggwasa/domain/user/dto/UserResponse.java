package com.growthon.gonggwasa.domain.user.dto;

import com.growthon.gonggwasa.domain.user.entity.User;

public record UserResponse(
        Long id,
        String email,
        String nickname,
        String avatarUrl
) {
    public static UserResponse from(User user) {
        return new UserResponse(
                user.getId(),
                user.getEmail(),
                user.getNickname(),
                user.getAvatarUrl()
        );
    }
}
