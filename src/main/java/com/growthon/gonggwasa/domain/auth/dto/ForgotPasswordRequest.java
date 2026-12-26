package com.growthon.gonggwasa.domain.auth.dto;

import com.growthon.gonggwasa.global.validation.ValidationPatterns;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ForgotPasswordRequest(
        @NotBlank(message = "이메일을 입력해 주세요.")
        @Email(
                regexp = ValidationPatterns.EMAIL,
                message = "올바른 이메일 형식을 입력해 주세요."
        )
        @Size(max = 254, message = "이메일은 254자 이하여야 합니다.")
        String email
) {
}
