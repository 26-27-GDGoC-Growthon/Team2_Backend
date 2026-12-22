package com.growthon.gonggwasa.domain.auth.dto;

import jakarta.validation.constraints.NotBlank;

public record RefreshRequest(
        @NotBlank(message = "Refresh Token을 입력해 주세요.")
        String refreshToken
) {
}
