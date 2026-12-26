package com.growthon.gonggwasa.domain.user.dto;

import com.growthon.gonggwasa.domain.user.entity.User;

public record UserResponse(
        Long id,
        String email,
        String name,
        String avatarUrl
) {
    public static UserResponse from(User user) {
        return new UserResponse(
                user.getId(),
                user.getEmail(),
                user.getName(),
                user.getAvatarUrl()
        );
    }
}
