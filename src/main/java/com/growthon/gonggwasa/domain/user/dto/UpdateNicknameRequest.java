package com.growthon.gonggwasa.domain.user.dto;

import com.growthon.gonggwasa.global.validation.ValidationPatterns;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record UpdateNicknameRequest(
        @NotBlank(message = "닉네임을 입력해 주세요.")
        @Size(
                min = 2,
                max = 50,
                message = "닉네임은 2자 이상 50자 이하여야 합니다."
        )
        @Pattern(
                regexp = ValidationPatterns.NICKNAME,
                message = "닉네임은 한글, 영문, 숫자만 사용할 수 있습니다."
        )
        String nickname
) {
}
