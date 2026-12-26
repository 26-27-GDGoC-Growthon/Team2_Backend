package com.growthon.gonggwasa.domain.auth.dto;

import com.growthon.gonggwasa.global.validation.ValidationPatterns;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record ResetPasswordRequest(
        @NotBlank(message = "재설정 토큰을 입력해 주세요.")
        @Size(max = 200, message = "재설정 토큰이 올바르지 않습니다.")
        String token,

        @NotBlank(message = "새 비밀번호를 입력해 주세요.")
        @Size(
                min = 15,
                max = 72,
                message = "비밀번호는 15자 이상 72자 이하여야 합니다."
        )
        @Pattern(
                regexp = ValidationPatterns.PASSWORD,
                message = "비밀번호는 공백 없이 영문, 숫자, ASCII 특수문자만 사용할 수 있습니다."
        )
        String newPassword
) {
}
