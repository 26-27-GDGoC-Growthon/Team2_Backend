package com.growthon.gonggwasa.domain.oauth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record OAuthExchangeRequest(
        @NotBlank(message = "로그인 코드를 입력해 주세요.")
        @Size(max = 200, message = "로그인 코드가 올바르지 않습니다.")
        String code
) {
}
